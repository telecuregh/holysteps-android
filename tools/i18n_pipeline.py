#!/usr/bin/env python3
"""Versioned, resumable HolySteps translation-pack generator and certifier.

Secrets are read at runtime from environment, admin .env, or local.properties and are never written or printed.
Generated work stays under build/i18n-work until `certify` proves every required key and review batch.
"""
from __future__ import annotations
import argparse, hashlib, html, json, math, os, re, sys, time, urllib.request, urllib.error, unicodedata
from difflib import SequenceMatcher
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REQUIRED = ROOT / "app/src/test/resources/i18n-required.txt"
ASSETS = ROOT / "app/src/main/assets/i18n"
WORK = ROOT / "build/i18n-work"
GLOSSARY = ROOT / "localization/glossary/seed.json"
SCHEMA = 1
LOCALES = {
    "de": "German (Germany)", "es-419": "Latin American Spanish", "es-ES": "Spanish (Spain)",
    "pt-BR": "Brazilian Portuguese", "fr": "French", "fil": "Filipino", "it": "Italian (Italy)",
}
PH = re.compile(r"\{\d+\}")
MARKUP = re.compile(r"</?[A-Za-z][^>]*>|https?://\S+|\[[^]]+\]\([^)]+\)|`[^`]+`")
PROTECTED = re.compile(r"(\{\d+\}|</?[A-Za-z][^>]*>|https?://\S+|\[[^]]+\]\([^)]+\)|`[^`]+`|HolySteps)")
# Small CPU-capable OPUS-MT/Marian checkpoints. Regional Spanish variants deliberately share the generic model;
# they remain distinct packs and cannot certify until the locale-specific independent review passes.
MARIAN_MODELS = {
    "de": "Helsinki-NLP/opus-mt-en-de", "es-419": "Helsinki-NLP/opus-mt-en-es",
    "es-ES": "Helsinki-NLP/opus-mt-en-es", "pt-BR": "Helsinki-NLP/opus-mt-tc-big-en-pt",
    "fr": "Helsinki-NLP/opus-mt-en-fr", "fil": "Helsinki-NLP/opus-mt-en-tl",
    "it": "Helsinki-NLP/opus-mt-en-it",
}
M2M100_MODEL = "facebook/m2m100_418M"
SEMANTIC_MODEL = "sentence-transformers/all-MiniLM-L6-v2"
MULTILINGUAL_SEMANTIC_MODEL = "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2"
M2M_LANG = {"de":"de","es-419":"es","es-ES":"es","pt-BR":"pt","fr":"fr","fil":"tl","it":"it"}
LOCAL_REVIEW_MIN_SCORE = 0.68
MULTILINGUAL_REVIEW_MIN_SCORE = 0.68
# Review order v1 freezes the current Android/shared inventory ahead of appended
# iOS-only keys.  Keeping this prefix together means adding a new platform key
# changes only the former final partial batch and later batches; 171 already
# approved batches do not need to be scored again.  The hash prevents a silent
# edit or reorder of the frozen prefix from reusing evidence against new text.
REVIEW_V1_KEY_COUNT = 13682
REVIEW_V1_KEYS_SHA256 = "cf0ede9d9c038ef9bbe5b6e7bbce1beada8203e677b65acf10f7de1d32e6f912"

def sha(b: bytes) -> str: return hashlib.sha256(b).hexdigest()
def read_props() -> dict[str, str]:
    out = dict(os.environ)
    # Environment always wins. The shared admin .env is the normal local secret
    # store; local.properties remains supported for existing developer setups.
    for p in (ROOT.parent / "HolySteps-admin/.env", ROOT / "local.properties"):
        if not p.exists():
            continue
        for line in p.read_text("utf-8").splitlines():
            if "=" in line and not line.lstrip().startswith("#"):
                k, v = line.split("=", 1)
                value = v.strip()
                if len(value) >= 2 and value[0] == value[-1] and value[0] in ("'", '"'):
                    value = value[1:-1]
                out.setdefault(k.strip(), value)
    return out
def required() -> list[str]:
    # JSON objects cannot contain duplicate keys; preserve first-seen order while collapsing inventory duplicates.
    return list(dict.fromkeys(
        x.replace("\\n", "\n").replace("\\u0020", " ")
        for x in REQUIRED.read_text("utf-8").splitlines() if x
    ))
def paths(locale: str):
    d = WORK / locale; return d, d / f"{locale}.json", d / "state.json", d / "evidence.jsonl"
def atomic(path: Path, data: str):
    path.parent.mkdir(parents=True, exist_ok=True); tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(data, "utf-8"); tmp.replace(path)
def load_json(path: Path, default):
    try: return json.loads(path.read_text("utf-8"))
    except FileNotFoundError: return default

def glossary_qa(locale: str, pack: dict[str,str]) -> dict:
    seed=load_json(GLOSSARY,{"terms":[]})
    resolved=load_json(GLOSSARY.with_name(f"{locale}.json"),{"terms":{}}).get("terms",{})
    checked=0; enforced=0; violations=[]
    for term in seed.get("terms",[]):
        source=term.get("source","")
        hits=[k for k in pack if source and source.casefold() in k.casefold()]
        if not hits: continue
        checked+=len(hits)
        # A canonical glossary spelling is safe to require for a standalone UI
        # label. Requiring it as a literal substring in every sentence rejects
        # legitimate inflection, agreement and word-order changes. Sentence
        # occurrences remain counted as coverage and are assessed by semantic
        # review; only label-like occurrences use the deterministic literal gate.
        canonical_source=re.sub(r"[^\w]+"," ",source,flags=re.UNICODE).strip().casefold()
        enforce_hits=[k for k in hits if re.sub(r"[^\w]+"," ",k,flags=re.UNICODE).strip().casefold()==canonical_source]
        enforced+=len(enforce_hits)
        if not enforce_hits: continue
        target=resolved.get(term.get("id"))
        if not isinstance(target,str) or not target.strip(): violations.append(term.get("id","unknown"))
        elif any(target.casefold() not in pack[k].casefold() for k in enforce_hits): violations.append(term.get("id","unknown"))
    return {"glossaryFile":"localization/glossary/seed.json","checked":checked,"occurrenceChecked":checked,
            "enforcedChecked":enforced,"violations":len(set(violations)),"unresolved":sorted(set(violations))}

def apply_glossary_label_corrections(locale: str, pack: dict[str,str]) -> dict[str,str]:
    """Return deterministic corrections for exact/decorated standalone glossary labels."""
    seed=load_json(GLOSSARY,{"terms":[]})
    locale_glossary=load_json(GLOSSARY.with_name(f"{locale}.json"),{"terms":{},"shortLabels":{}})
    resolved=locale_glossary.get("terms",{})
    corrections={}
    for term in seed.get("terms",[]):
        source=term.get("source",""); target=resolved.get(term.get("id"))
        if not source or not isinstance(target,str) or not target.strip(): continue
        canonical_source=re.sub(r"[^\w]+"," ",source,flags=re.UNICODE).strip().casefold()
        for key,value in pack.items():
            if re.sub(r"[^\w]+"," ",key,flags=re.UNICODE).strip().casefold()!=canonical_source: continue
            if target.casefold() in value.casefold(): continue
            match=re.search(re.escape(source),key,flags=re.IGNORECASE)
            corrections[key]=(key[:match.start()]+target+key[match.end():]) if match else target
    for source,target in locale_glossary.get("shortLabels",{}).items():
        if source in pack and isinstance(target,str) and target.strip() and pack[source]!=target:
            corrections[source]=target
    return corrections

def signatures(s: str):
    return sorted(PH.findall(s)), sorted(MARKUP.findall(s)), s.count("\n")

def issue_corrections(result: dict, batch_keys: set[str]) -> dict[str, str]:
    """Accept common reviewer field names while never allowing an unknown source key."""
    corrections={}
    for issue in result.get("issues",[]):
        if not isinstance(issue,dict): continue
        key=issue.get("key")
        corrected=next((issue.get(name) for name in
                        ("corrected","corrected_value","suggestion","suggested_translation","translation")
                        if isinstance(issue.get(name),str) and issue.get(name).strip()),None)
        if key in batch_keys and corrected: corrections[key]=corrected
    return corrections
def validate_map(locale: str, pack: dict[str, str], complete: bool = False) -> list[str]:
    keys = required(); errors=[]
    if complete:
        missing=[k for k in keys if k not in pack]
        extra=[k for k in pack if k not in set(keys)]
        if missing: errors.append(f"missing {len(missing)} required keys")
        if extra: errors.append(f"contains {len(extra)} unknown keys")
    for en, tr in pack.items():
        if not isinstance(tr, str) or not tr.strip(): errors.append(f"blank/non-string: {en[:80]}"); continue
        if signatures(en) != signatures(tr): errors.append(f"placeholder/markup/newline mismatch: {en[:80]}")
        try: html.unescape(tr)
        except Exception: errors.append(f"invalid entities: {en[:80]}")
    return errors

def protected_segments(text: str) -> list[tuple[bool, str]]:
    """Split translatable prose from tokens that must survive byte-for-byte, including newlines and emoji."""
    out=[]
    for line_no,line in enumerate(text.split("\n")):
        if line_no: out.append((True,"\n"))
        pos=0
        for m in PROTECTED.finditer(line):
            if m.start()>pos: out.append((False,line[pos:m.start()]))
            out.append((True,m.group(0))); pos=m.end()
        if pos<len(line): out.append((False,line[pos:]))
    final=[]
    for protected,part in out:
        if protected: final.append((True,part)); continue
        start=0
        for i,ch in enumerate(part):
            if unicodedata.category(ch) in ("So","Sk") or ch in ("\ufe0f","\u200d","\u20e3"):
                if i>start: final.append((False,part[start:i]))
                final.append((True,ch)); start=i+1
        if start<len(part): final.append((False,part[start:]))
    return final

def translate_preserving(text: str, translate_plain) -> str:
    pieces=[]
    for protected,part in protected_segments(text):
        if protected or not part.strip(): pieces.append(part)
        else:
            lead=part[:len(part)-len(part.lstrip())]; trail=part[len(part.rstrip()):]
            core=part.strip(); pieces.append(lead+translate_plain(core)+trail)
    return "".join(pieces)

def translate_many_preserving(strings: list[str], translate_plain_many) -> list[str]:
    """Batch equivalent of translate_preserving for local model throughput."""
    layouts=[]; prose=[]
    for source in strings:
        layout=[]
        for protected,part in protected_segments(source):
            if protected or not part.strip(): layout.append((part,None,None)); continue
            lead=part[:len(part)-len(part.lstrip())]; trail=part[len(part.rstrip()):]
            slot=len(prose); prose.append(part.strip()); layout.append((lead,slot,trail))
        layouts.append(layout)
    translated=translate_plain_many(prose) if prose else []
    if len(translated)!=len(prose) or any(not isinstance(value,str) or not value.strip() for value in translated):
        raise ValueError("batch translator returned missing, extra, or blank prose segments")
    return ["".join(original if slot is None else original+translated[slot]+trail
                   for original,slot,trail in layout) for layout in layouts]

def length_sorted_batches(texts: list[str], batch_size: int):
    """Yield globally length-sorted chunks and their original indexes."""
    ordered=sorted(enumerate(texts),key=lambda item:(len(item[1]),item[0]))
    for start in range(0,len(ordered),batch_size):
        chunk=ordered[start:start+batch_size]
        yield [index for index,_ in chunk],[text for _,text in chunk]

def stable_review_items(pack: dict[str,str]) -> list[tuple[str,str]]:
    """Group similar inputs while appending later inventory generations safely."""
    keys=required()
    if len(keys)>=REVIEW_V1_KEY_COUNT:
        frozen=keys[:REVIEW_V1_KEY_COUNT]
        frozen_hash=sha(json.dumps(frozen,ensure_ascii=False,separators=(",",":")).encode())
        if frozen_hash!=REVIEW_V1_KEYS_SHA256:
            raise SystemExit("Review-order v1 inventory prefix changed; existing approvals cannot be reused")
        frozen_set=set(frozen)
        first=sorted(((key,value) for key,value in pack.items() if key in frozen_set),
                     key=lambda item:(len(item[0]),item[0]))
        later=sorted(((key,value) for key,value in pack.items() if key not in frozen_set),
                     key=lambda item:(len(item[0]),item[0]))
        return first+later
    return sorted(pack.items(),key=lambda item:(len(item[0]),item[0]))

def short_label_overrides(locale: str) -> dict[str,str]:
    """Authoritative exact labels used where sentence embeddings are unreliable.

    Canonical glossary terms must be accepted here as well as curated short
    labels. Otherwise a low embedding score can make the review model replace a
    deterministic glossary correction, and the next review invocation changes
    it back forever.
    """
    data=load_json(GLOSSARY.parent/f"{locale}.json",{})
    resolved=data.get("terms",{})
    labels={}
    if isinstance(resolved,dict):
        seed=load_json(GLOSSARY,{"terms":[]})
        for term in seed.get("terms",[]):
            source=term.get("source",""); target=resolved.get(term.get("id"))
            if not source or not isinstance(target,str) or not target.strip(): continue
            for variant in {source,source.capitalize(),source.title()}:
                labels[variant]=target
    curated=data.get("shortLabels",{})
    if isinstance(curated,dict): labels.update(curated)
    return labels

def decoder_token_budget(encoded, multiplier: int = 3, padding: int = 20) -> int:
    longest=int(encoded["attention_mask"].sum(dim=1).max().item())
    return min(512,max(16,longest*multiplier+padding))

class MarianProvider:
    """Lazy local OPUS-MT provider. Importing the pipeline never imports Torch or downloads a model."""
    def __init__(self, locale: str):
        self.locale=locale; self.model_id=MARIAN_MODELS[locale]
        try:
            from transformers import MarianMTModel, MarianTokenizer
        except ImportError as e:
            raise SystemExit("Marian provider needs the optional local dependencies; see tools/I18N-PIPELINE.md") from e
        self.tokenizer=MarianTokenizer.from_pretrained(self.model_id)
        self.model=MarianMTModel.from_pretrained(self.model_id)
        self.model.eval()
        commit=getattr(self.model.config,"_commit_hash",None) or getattr(self.tokenizer,"init_kwargs",{}).get("_commit_hash")
        self.model_evidence=self.model_id+("@"+commit if commit else "@main")
    def plain(self, text: str) -> str:
        if not re.search(r"\w",text,flags=re.UNICODE): return text
        encoded=self.tokenizer([text],return_tensors="pt",padding=True,truncation=True,max_length=512)
        new_limit=decoder_token_budget(encoded)
        output=self.model.generate(**encoded,max_new_tokens=new_limit,num_beams=1)
        decoded=self.tokenizer.batch_decode(output,skip_special_tokens=True)[0]
        if decoded.strip(): return decoded
        output=self.model.generate(**encoded,max_new_tokens=min(512,new_limit*2),num_beams=4)
        decoded=self.tokenizer.batch_decode(output,skip_special_tokens=True)[0]
        # A few checkpoints return EOS for isolated function words (for
        # example Portuguese "of"). Preserve the source rather than inventing
        # text; the independent M2M semantic review must then correct it before
        # certification can succeed.
        return decoded if decoded.strip() else text
    def translate(self, strings: list[str]) -> dict[str,str]:
        # Translate all prose segments in one tensor batch. Protected tokens are
        # reconstructed in place afterwards, so speed does not weaken fidelity.
        layouts=[]; prose=[]
        for source in strings:
            layout=[]
            for protected,part in protected_segments(source):
                if protected or not part.strip(): layout.append((part,None)); continue
                lead=part[:len(part)-len(part.lstrip())]; trail=part[len(part.rstrip()):]
                slot=len(prose); prose.append(part.strip()); layout.append((lead+trail,slot,len(lead)))
            layouts.append(layout)
        translations=[None]*len(prose)
        if prose:
            for indexes,chunk in length_sorted_batches(prose,32):
                encoded=self.tokenizer(chunk,return_tensors="pt",padding=True,truncation=True,max_length=512)
                output=self.model.generate(**encoded,max_new_tokens=decoder_token_budget(encoded),num_beams=1)
                decoded=self.tokenizer.batch_decode(output,skip_special_tokens=True)
                if len(decoded)!=len(chunk): raise ValueError("Marian returned missing or extra prose segments")
                for index,value in zip(indexes,decoded): translations[index]=value
            translations=[value if isinstance(value,str) and value.strip() else self.plain(source)
                          for source,value in zip(prose,translations)]
        result={}
        for source,layout in zip(strings,layouts):
            pieces=[]
            for entry in layout:
                if len(entry)==2: pieces.append(entry[0]); continue
                whitespace,slot,lead_len=entry
                pieces.append(whitespace[:lead_len]+translations[slot]+whitespace[lead_len:])
            value="".join(pieces)
            # Some OPUS French checkpoints emit ASCII backticks as apostrophes.
            # When the source contains no code span, normalize them so ordinary
            # French elision cannot be misclassified as invented Markdown code.
            result[source]=value if "`" in source else value.replace("`","'")
        return result

def semantic_score(source: str, roundtrip: str) -> float:
    """Deterministic round-trip similarity after removing tokens intentionally protected from translation."""
    def clean(value: str) -> str:
        prose=" ".join(part for protected,part in protected_segments(value) if not protected)
        return " ".join(re.findall(r"[a-z0-9]+",prose.casefold()))
    a,b=clean(source),clean(roundtrip)
    if not a and not b: return 1.0
    if not a or not b: return 0.0
    return SequenceMatcher(None,a,b,autojunk=False).ratio()

class LocalSemanticScorer:
    """Lazy, local sentence-meaning scorer; never contacts an inference API."""
    def __init__(self):
        try:
            import torch
            from transformers import AutoModel, AutoTokenizer
        except ImportError as e:
            raise SystemExit("Local semantic review needs the optional dependencies; see tools/I18N-PIPELINE.md") from e
        self.torch=torch
        self.tokenizer=AutoTokenizer.from_pretrained(SEMANTIC_MODEL)
        self.model=AutoModel.from_pretrained(SEMANTIC_MODEL); self.model.eval()
        commit=getattr(self.model.config,"_commit_hash",None) or getattr(self.tokenizer,"init_kwargs",{}).get("_commit_hash")
        self.model_evidence=SEMANTIC_MODEL+("@"+commit if commit else "@main")

    def _embeddings(self,texts: list[str]):
        batches=[]
        for start in range(0,len(texts),32):
            encoded=self.tokenizer(texts[start:start+32],return_tensors="pt",padding=True,truncation=True,max_length=512)
            with self.torch.no_grad(): output=self.model(**encoded).last_hidden_state
            mask=encoded["attention_mask"].unsqueeze(-1).expand(output.size()).float()
            pooled=(output*mask).sum(1)/mask.sum(1).clamp(min=1e-9)
            batches.append(self.torch.nn.functional.normalize(pooled,p=2,dim=1))
        return self.torch.cat(batches,dim=0)

    def score_many(self,pairs: list[tuple[str,str]]) -> list[float]:
        lexical=[semantic_score(source,roundtrip) for source,roundtrip in pairs]
        embeddings=self._embeddings([text for pair in pairs for text in pair])
        cosines=(embeddings[0::2]*embeddings[1::2]).sum(dim=1).tolist()
        return [near if near>=0.98 else max(near,max(0.0,min(1.0,float(cosine))))
                for near,cosine in zip(lexical,cosines)]

    def score(self,source: str,roundtrip: str) -> float:
        return self.score_many([(source,roundtrip)])[0]

class MultilingualSemanticScorer:
    """Direct English/target-language scorer using one Apache-2.0 multilingual embedding space."""
    def __init__(self):
        try:
            import torch
            from transformers import AutoModel, AutoTokenizer
        except ImportError as e:
            raise SystemExit("Multilingual semantic review needs the optional dependencies; see tools/I18N-PIPELINE.md") from e
        self.torch=torch
        self.tokenizer=AutoTokenizer.from_pretrained(MULTILINGUAL_SEMANTIC_MODEL)
        self.model=AutoModel.from_pretrained(MULTILINGUAL_SEMANTIC_MODEL); self.model.eval()
        commit=getattr(self.model.config,"_commit_hash",None) or getattr(self.tokenizer,"init_kwargs",{}).get("_commit_hash")
        self.model_evidence=MULTILINGUAL_SEMANTIC_MODEL+("@"+commit if commit else "@main")

    def _embeddings(self,texts: list[str]):
        batches=[]
        for start in range(0,len(texts),64):
            encoded=self.tokenizer(texts[start:start+64],return_tensors="pt",padding=True,truncation=True,max_length=512)
            with self.torch.no_grad(): output=self.model(**encoded).last_hidden_state
            mask=encoded["attention_mask"].unsqueeze(-1).expand(output.size()).float()
            pooled=(output*mask).sum(1)/mask.sum(1).clamp(min=1e-9)
            batches.append(self.torch.nn.functional.normalize(pooled,p=2,dim=1))
        return self.torch.cat(batches,dim=0)

    def score_many(self,pairs: list[tuple[str,str]]) -> list[float]:
        if not pairs: return []
        embeddings=self._embeddings([text for pair in pairs for text in pair])
        cosines=(embeddings[0::2]*embeddings[1::2]).sum(dim=1).tolist()
        # Exact/protected-token-only pairs remain deterministic; all other values are direct cross-lingual cosines.
        lexical=[semantic_score(source,target) for source,target in pairs]
        return [near if near>=0.98 else max(0.0,min(1.0,float(cosine)))
                for near,cosine in zip(lexical,cosines)]

class MultilingualReviewProvider:
    """Scores every source/translation directly and uses M2M100 for low-score adjudication.

    Short, correct labels can sit just below the direct multilingual cosine threshold.  For those
    cases the independent M2M100 round-trip plus the English semantic model acts as a second gate;
    it also remains the correction model when both gates reject the existing translation.
    """
    def __init__(self, locale: str):
        self.locale=locale; self.provider_name="multilingual"
        self.semantic=MultilingualSemanticScorer()
        self.model_evidence=self.semantic.model_evidence
        self._corrector=None

    @property
    def correction_invoked(self) -> bool: return self._corrector is not None

    @property
    def correction_model_evidence(self) -> str:
        return self._corrector.model_evidence if self._corrector else M2M100_MODEL+"@not-invoked"

    @property
    def fallback_semantic_model_evidence(self) -> str:
        return (self._corrector.semantic.model_evidence
                if self._corrector and self._corrector.semantic else SEMANTIC_MODEL+"@not-invoked")

    def _m2m(self):
        if self._corrector is None: self._corrector=M2M100ReviewProvider(self.locale)
        return self._corrector

    def roundtrip_score_many(self, sources: list[str], translations: list[str]) -> tuple[list[str],list[float]]:
        if not sources: return [],[]
        reviewer=self._m2m()
        backs=reviewer.backtranslate_many(translations)
        return backs,reviewer.semantic.score_many(list(zip(sources,backs)))

    def correction_many(self,sources: list[str]) -> list[str]:
        if not sources: return []
        return self._m2m().correction_many(sources)

class M2M100ReviewProvider:
    """Independent local reviewer/back-translator, distinct from Marian generation."""
    def __init__(self, locale: str, load_semantic: bool = True):
        self.locale=locale; self.lang=M2M_LANG[locale]; self.model_id=M2M100_MODEL; self.provider_name="m2m100"
        try:
            from transformers import M2M100ForConditionalGeneration, M2M100Tokenizer
        except ImportError as e:
            raise SystemExit("M2M100 review needs the optional local dependencies; see tools/I18N-PIPELINE.md") from e
        self.tokenizer=M2M100Tokenizer.from_pretrained(self.model_id)
        self.model=M2M100ForConditionalGeneration.from_pretrained(self.model_id); self.model.eval()
        self.semantic=LocalSemanticScorer() if load_semantic else None
        commit=getattr(self.model.config,"_commit_hash",None) or getattr(self.tokenizer,"init_kwargs",{}).get("_commit_hash")
        self.model_evidence=self.model_id+("@"+commit if commit else "@main")
    def plain(self,text: str,source: str,target: str) -> str:
        return self.plain_many([text],source,target)[0]
    def plain_many(self,texts: list[str],source: str,target: str) -> list[str]:
        self.tokenizer.src_lang=source
        translated=[None]*len(texts)
        for indexes,chunk in length_sorted_batches(texts,16):
            encoded=self.tokenizer(chunk,return_tensors="pt",padding=True,truncation=True,max_length=512)
            output=self.model.generate(**encoded,forced_bos_token_id=self.tokenizer.get_lang_id(target),
                                       max_new_tokens=decoder_token_budget(encoded),num_beams=2)
            decoded=self.tokenizer.batch_decode(output,skip_special_tokens=True)
            if len(decoded)!=len(chunk): raise ValueError("M2M100 returned missing or extra prose segments")
            for offset,value in enumerate(decoded):
                if isinstance(value,str) and value.strip(): continue
                retry_encoded=self.tokenizer([chunk[offset]],return_tensors="pt",padding=True,
                                             truncation=True,max_length=512)
                retry_output=self.model.generate(
                    **retry_encoded,forced_bos_token_id=self.tokenizer.get_lang_id(target),
                    max_new_tokens=max(64,decoder_token_budget(retry_encoded)),num_beams=4)
                retry_decoded=self.tokenizer.batch_decode(retry_output,skip_special_tokens=True)
                if len(retry_decoded)!=1 or not isinstance(retry_decoded[0],str) or not retry_decoded[0].strip():
                    raise ValueError("M2M100 returned a missing or blank prose segment after individual retry")
                decoded[offset]=retry_decoded[0]
            for index,value in zip(indexes,decoded): translated[index]=value
        if any(not isinstance(value,str) or not value.strip() for value in translated):
            raise ValueError("M2M100 returned a missing or blank prose segment")
        return translated
    def backtranslate(self,text: str) -> str:
        return translate_preserving(text,lambda p:self.plain(p,self.lang,"en"))
    def backtranslate_many(self,texts: list[str]) -> list[str]:
        return translate_many_preserving(texts,lambda prose:self.plain_many(prose,self.lang,"en"))
    def correction(self,source: str) -> str:
        return translate_preserving(source,lambda p:self.plain(p,"en",self.lang))
    def correction_many(self,texts: list[str]) -> list[str]:
        return translate_many_preserving(texts,lambda prose:self.plain_many(prose,"en",self.lang))
    def score(self,source: str,roundtrip: str) -> float:
        if self.semantic is None: raise RuntimeError("round-trip semantic scorer was not loaded")
        return self.semantic.score(source,roundtrip)

def local_review_batch(items: dict[str,str], reviewer, minimum: float = LOCAL_REVIEW_MIN_SCORE) -> dict:
    scores={}; corrections={}; roundtrip_hashes={}
    sources=list(items); translations=[items[source] for source in sources]
    backs=(reviewer.backtranslate_many(translations) if hasattr(reviewer,"backtranslate_many")
           else [reviewer.backtranslate(value) for value in translations])
    pairs=list(zip(sources,backs))
    batch_scores=(reviewer.semantic.score_many(pairs) if hasattr(reviewer,"semantic")
                  else [reviewer.score(*pair) if hasattr(reviewer,"score") else semantic_score(*pair) for pair in pairs])
    failed_sources=[]
    for source,back,score in zip(sources,backs,batch_scores):
        roundtrip_hashes[source]=sha(back.encode()); scores[source]=score
        if score<minimum: failed_sources.append(source)
    overrides=short_label_overrides(reviewer.locale)
    override_approvals={source:items[source] for source in failed_sources
                        if overrides.get(source)==items[source]}
    correction_sources=[source for source in failed_sources if source not in override_approvals]
    candidates=(reviewer.correction_many(correction_sources) if correction_sources and hasattr(reviewer,"correction_many")
                else [reviewer.correction(source) for source in correction_sources])
    safe=[(source,candidate) for source,candidate in zip(correction_sources,candidates)
          if not validate_map(reviewer.locale,{source:candidate})]
    candidate_backs=(reviewer.backtranslate_many([candidate for _,candidate in safe]) if safe and hasattr(reviewer,"backtranslate_many")
                     else [reviewer.backtranslate(candidate) for _,candidate in safe])
    candidate_pairs=[(source,back) for (source,_),back in zip(safe,candidate_backs)]
    candidate_scores=(reviewer.semantic.score_many(candidate_pairs) if candidate_pairs and hasattr(reviewer,"semantic")
                      else [reviewer.score(*pair) if hasattr(reviewer,"score") else semantic_score(*pair) for pair in candidate_pairs])
    for (source,candidate),candidate_back,candidate_score in zip(safe,candidate_backs,candidate_scores):
        if candidate_score>=minimum and candidate_score>scores[source]:
            # Marian can return the existing translation unchanged while its
            # individually retried round-trip clears the semantic gate. Treat
            # that as review evidence, not a pack correction: rewriting an
            # identical value needlessly invalidates/rebases evidence and made
            # every resume revisit the same early batch.
            if candidate != items[source]: corrections[source]=candidate
            scores[source]=candidate_score
            roundtrip_hashes[source]=sha(candidate_back.encode())
    failures=[k for k,v in scores.items() if v<minimum and k not in corrections and k not in override_approvals]
    return {"approved":not failures,"scores":scores,"corrections":corrections,"failures":failures,
            "overrideApprovals":override_approvals,
            "roundtrip_hashes":roundtrip_hashes,"minimum":minimum}

def multilingual_review_batch(items: dict[str,str], reviewer,
                              minimum: float = MULTILINGUAL_REVIEW_MIN_SCORE) -> dict:
    """Score all pairs directly, then independently round-trip low-scoring pairs before repair."""
    sources=list(items); translations=[items[source] for source in sources]
    pairs=list(zip(sources,translations))
    batch_scores=reviewer.semantic.score_many(pairs)
    if len(batch_scores)!=len(pairs): raise ValueError("multilingual scorer returned missing or extra scores")
    scores={source:score for source,score in zip(sources,batch_scores)}
    comparison_hashes={source:sha((source+"\0"+items[source]).encode()) for source in sources}
    failed_sources=[source for source in sources if scores[source]<minimum]
    overrides=short_label_overrides(reviewer.locale)
    override_approvals={source:items[source] for source in failed_sources if overrides.get(source)==items[source]}
    fallback_sources=[source for source in failed_sources if source not in override_approvals]
    fallback_translations=[items[source] for source in fallback_sources]
    fallback_backs,fallback_scores=reviewer.roundtrip_score_many(fallback_sources,fallback_translations)
    fallback_approvals={}
    fallback_hashes={}
    for source,back,score in zip(fallback_sources,fallback_backs,fallback_scores):
        if score>=LOCAL_REVIEW_MIN_SCORE:
            fallback_approvals[source]=items[source]
            fallback_hashes[source]=sha(back.encode())
            scores[source]=score
    correction_sources=[source for source in fallback_sources if source not in fallback_approvals]
    candidates=reviewer.correction_many(correction_sources) if correction_sources else []
    safe=[(source,candidate) for source,candidate in zip(correction_sources,candidates)
          if not validate_map(reviewer.locale,{source:candidate})]
    candidate_scores=reviewer.semantic.score_many(safe)
    corrections={}
    direct_corrections=[]
    fallback_correction_sources=[]
    fallback_correction_values=[]
    for (source,candidate),candidate_score in zip(safe,candidate_scores):
        if candidate_score>=minimum:
            direct_corrections.append((source,candidate,candidate_score))
        else:
            fallback_correction_sources.append(source); fallback_correction_values.append(candidate)
    candidate_backs,candidate_fallback_scores=reviewer.roundtrip_score_many(
        fallback_correction_sources,fallback_correction_values)
    fallback_corrections=[(source,candidate,score,back) for source,candidate,score,back in zip(
        fallback_correction_sources,fallback_correction_values,candidate_fallback_scores,candidate_backs)
        if score>=LOCAL_REVIEW_MIN_SCORE]
    for source,candidate,candidate_score in direct_corrections:
        if candidate_score>scores[source]:
            if candidate!=items[source]: corrections[source]=candidate
            scores[source]=candidate_score
            comparison_hashes[source]=sha((source+"\0"+candidate).encode())
    for source,candidate,candidate_score,back in fallback_corrections:
        if candidate_score>scores[source]:
            if candidate!=items[source]: corrections[source]=candidate
            scores[source]=candidate_score
            comparison_hashes[source]=sha((source+"\0"+candidate).encode())
            fallback_hashes[source]=sha(back.encode())
    failures=[source for source in sources
              if scores[source]<minimum and source not in corrections and source not in override_approvals
              and source not in fallback_approvals]
    return {"approved":not failures,"scores":scores,"corrections":corrections,"failures":failures,
            "overrideApprovals":override_approvals,"comparison_hashes":comparison_hashes,"minimum":minimum,
            "fallbackApprovals":fallback_approvals,"fallback_roundtrip_hashes":fallback_hashes,
            "fallbackMinimum":LOCAL_REVIEW_MIN_SCORE,"scoredItems":len(pairs),
            "initialBelowThreshold":len(failed_sources)}

def local_evidence_fields(reviewer, result: dict) -> dict:
    """Provider-specific, certificate-validated evidence for one fully scored batch."""
    if getattr(reviewer,"provider_name","")=="multilingual":
        return {"provider":"multilingual","method":"direct-cross-lingual-semantic",
                "model":reviewer.model_evidence,
                "correctionModel":reviewer.correction_model_evidence,
                "correctionModelInvoked":reviewer.correction_invoked,
                "roundtripFallbackModel":reviewer.correction_model_evidence,
                "roundtripFallbackSemanticModel":reviewer.fallback_semantic_model_evidence,
                "roundtripFallbackItems":len(result["fallback_roundtrip_hashes"]),
                "roundtripFallbackMinimum":result["fallbackMinimum"],
                "roundtripFallbackSetSha256":sha(json.dumps(result["fallback_roundtrip_hashes"],sort_keys=True).encode()),
                "scoredItems":result["scoredItems"],
                "initialBelowThreshold":result["initialBelowThreshold"],
                "semantic_set_sha256":sha(json.dumps(result["comparison_hashes"],sort_keys=True).encode())}
    return {"provider":"m2m100","method":"round-trip-semantic","model":reviewer.model_evidence,
            "semanticModel":reviewer.semantic.model_evidence,
            "roundtrip_set_sha256":sha(json.dumps(result["roundtrip_hashes"],sort_keys=True).encode())}

def valid_review_evidence(e: dict, pack_hash: str, batch_size: int | None = None) -> bool:
    if not (e.get("kind")=="review" and e.get("approved") and e.get("pack_sha256")==pack_hash): return False
    if batch_size is not None and e.get("batchSize")!=batch_size: return False
    minimum=e.get("minimumScore"); achieved=e.get("achievedMinimum")
    scores_are_valid=(isinstance(minimum,(int,float)) and not isinstance(minimum,bool) and
                      isinstance(achieved,(int,float)) and not isinstance(achieved,bool) and
                      math.isfinite(minimum) and math.isfinite(achieved) and
                      achieved>=minimum)
    overrides=e.get("overrideItems",{})
    overrides_are_valid=(isinstance(overrides,dict) and
                         all(isinstance(k,str) and isinstance(v,str) for k,v in overrides.items()) and
                         all(short_label_overrides(str(e.get("locale",""))).get(k)==v for k,v in overrides.items()))
    common=(overrides_are_valid and e.get("glossaryFile")=="localization/glossary/seed.json" and
            e.get("glossaryViolations")==0)
    if e.get("provider")=="m2m100":
        return (e.get("method")=="round-trip-semantic" and scores_are_valid and
                minimum==LOCAL_REVIEW_MIN_SCORE and str(e.get("model","")).startswith(M2M100_MODEL+"@") and
                str(e.get("semanticModel","")).startswith(SEMANTIC_MODEL+"@") and common and
                bool(e.get("roundtrip_set_sha256")))
    if e.get("provider")=="multilingual":
        correction_model=str(e.get("correctionModel","")); invoked=e.get("correctionModelInvoked")
        correction_valid=(invoked is True and correction_model.startswith(M2M100_MODEL+"@") and
                          not correction_model.endswith("@not-invoked")) or (
                          invoked is False and correction_model==M2M100_MODEL+"@not-invoked")
        fallback_items=e.get("roundtripFallbackItems")
        fallback_model=str(e.get("roundtripFallbackModel",""))
        fallback_semantic=str(e.get("roundtripFallbackSemanticModel",""))
        fallback_models_present=(fallback_model.startswith(M2M100_MODEL+"@") and
                                 not fallback_model.endswith("@not-invoked") and
                                 fallback_semantic.startswith(SEMANTIC_MODEL+"@") and
                                 not fallback_semantic.endswith("@not-invoked"))
        fallback_models_absent=(fallback_model==M2M100_MODEL+"@not-invoked" and
                                fallback_semantic==SEMANTIC_MODEL+"@not-invoked")
        fallback_valid=(isinstance(fallback_items,int) and not isinstance(fallback_items,bool) and
                        fallback_items>=0 and e.get("roundtripFallbackMinimum")==LOCAL_REVIEW_MIN_SCORE and
                        bool(e.get("roundtripFallbackSetSha256")) and
                        (fallback_models_present if fallback_items>0 else
                         (fallback_models_present or fallback_models_absent)))
        return (e.get("method")=="direct-cross-lingual-semantic" and scores_are_valid and
                minimum==MULTILINGUAL_REVIEW_MIN_SCORE and
                str(e.get("model","")).startswith(MULTILINGUAL_SEMANTIC_MODEL+"@") and
                correction_valid and isinstance(e.get("scoredItems"),int) and e.get("scoredItems")>0 and
                fallback_valid and common and bool(e.get("semantic_set_sha256")))
    return False

def rebase_unchanged_reviews(evidence: list[dict], old_hash: str, new_hash: str,
                             changed_batch: int | set[int], batch_size: int) -> list[dict]:
    """Carry approvals across a correction only for batches whose content did not change."""
    changed_batches={changed_batch} if isinstance(changed_batch,int) else set(changed_batch)
    rebased={}
    for item in evidence:
        if not valid_review_evidence(item,old_hash,batch_size) or item.get("batch") in changed_batches: continue
        copy=dict(item); copy["pack_sha256"]=new_hash; copy["rebasedFromPackSha256"]=old_hash
        copy["rebasedAfterBatches"]=sorted(changed_batches)
        if len(changed_batches)==1: copy["rebasedAfterBatch"]=next(iter(changed_batches))
        copy["at"]=int(time.time()); rebased[copy["batch"]]=copy
    return [rebased[batch] for batch in sorted(rebased)]

def appended_key_batches(old_count: int, new_count: int, batch_size: int) -> set[int]:
    """Batches whose membership changes when review-order-v1 keys are appended."""
    if new_count<=old_count: return set()
    return set(range(old_count//batch_size,(new_count+batch_size-1)//batch_size))

def rewrite_review_evidence(path: Path, previous: list[dict], reviews: list[dict], additions: list[dict] = []):
    """Keep durable generation/correction history plus one current approval per batch.

    Superseded review approvals have no release value once the pack hash changes. Appending a full
    rebased approval set after every correction made evidence grow quadratically (hundreds of MB for
    one locale), which slowed certification without adding audit information.
    """
    history=[item for item in previous if item.get("kind")!="review"]
    by_batch={item["batch"]:item for item in reviews if isinstance(item.get("batch"),int)}
    records=[*history,*additions,*[by_batch[batch] for batch in sorted(by_batch)]]
    atomic(path,"".join(json.dumps(record,ensure_ascii=False)+"\n" for record in records))

def providers() -> list[tuple[str, str, str, str]]:
    p=read_props()
    default_base="https://generativelanguage.googleapis.com/v1beta/openai/"
    configured=[]
    paid_key=p.get("GEMINI_PAID_API_KEY", "")
    free_key=p.get("GEMINI_API_KEY", "")
    if paid_key:
        configured.append(("paid", paid_key, p.get("GEMINI_PAID_MODEL") or p.get("AI_MODEL", "gemini-flash-lite-latest"), p.get("GEMINI_PAID_BASE_URL") or p.get("GEMINI_BASE_URL", default_base)))
    if free_key and free_key != paid_key:
        configured.append(("free", free_key, p.get("GEMINI_FREE_MODEL") or p.get("AI_MODEL", "gemini-flash-lite-latest"), p.get("GEMINI_BASE_URL", default_base)))
    if not configured: raise SystemExit("No configured Gemini API key; no generation started.")
    result=[]
    for label,key,model,base in configured:
        base=base.rstrip("/")
        if not base.startswith("https://generativelanguage.googleapis.com/"):
            raise SystemExit("Refusing unapproved translation provider URL")
        result.append((label,key,model,base+"/chat/completions"))
    return result
def provider():
    _,key,model,url=providers()[0]
    return key,model,url
def call(system: str, payload: dict) -> tuple[dict, str]:
    configured=providers()
    for index,(label,key,model,url) in enumerate(configured):
        body=json.dumps({"model":model,"temperature":0.1,"response_format":{"type":"json_object"},
            "messages":[{"role":"system","content":system},{"role":"user","content":json.dumps(payload, ensure_ascii=False)}]}).encode()
        req=urllib.request.Request(url, body, {"Authorization":"Bearer "+key,"Content-Type":"application/json"})
        try:
            with urllib.request.urlopen(req, timeout=120) as r: result=json.load(r)
        except urllib.error.HTTPError as e:
            fallback_allowed=e.code in (400,401,403,429) or 500 <= e.code < 600
            if fallback_allowed and index+1 < len(configured):
                print(f"Gemini {label} provider unavailable (HTTP {e.code}); trying {configured[index+1][0]} fallback.",file=sys.stderr,flush=True)
                continue
            raise
        text=result["choices"][0]["message"]["content"].strip()
        if text.startswith("```"): text=re.sub(r"^```(?:json)?\s*|\s*```$", "", text)
        return json.loads(text), result.get("model", model)
    raise SystemExit("No Gemini provider accepted the request")

def generate(locale: str, batch_size: int, limit: int, delay: float = 0, provider_name: str = "gemini"):
    d, pack_p, state_p, ev_p=paths(locale); pack=load_json(pack_p, {}); keys=required()
    # Length-bucketed batches avoid padding a one-word label to the size of a
    # long legal/health paragraph. This changes only processing order.
    todo=sorted((k for k in keys if k not in pack),key=lambda value:(len(value),value)); batches=0
    system=f"""You are the HolySteps localization specialist for {LOCALES[locale]}. Translate app UI copy from English.
Return ONLY a JSON object mapping every exact English key to its translation. Preserve every {{number}} placeholder,
URL, Markdown/HTML/code token, newline count, product name, and emoji exactly. Preserve medical, consent, privacy,
legal and safety meaning without adding claims or weakening cautions. Use warm, direct, respectful language; avoid
stereotypes. Use the requested regional variety, units only when the source changes them, and consistent terminology."""
    # Do not load/download a local model when this locale is already complete.
    local_provider=MarianProvider(locale) if provider_name=="marian" and todo else None
    while todo and (limit <= 0 or batches < limit):
        batch=todo[:batch_size]; bid=len(pack)//batch_size
        last = None
        for attempt in range(5):
            try:
                if local_provider:
                    out=local_provider.translate(batch); model=local_provider.model_evidence
                else:
                    out, model=call(system, {"schema":SCHEMA,"locale":locale,"strings":batch})
                if set(out) != set(batch):
                    raise ValueError("provider returned missing/extra keys")
                batch_errors=validate_map(locale,out)
                if batch_errors:
                    raise ValueError(batch_errors[0])
                last=None
                break
            except (urllib.error.URLError, TimeoutError, KeyError, ValueError, json.JSONDecodeError) as e:
                last=e
                retryable = not isinstance(e, urllib.error.HTTPError) or e.code == 429 or 500 <= e.code < 600
                if not retryable or attempt == 4: break
                retry_after = int(e.headers.get("Retry-After", "0")) if isinstance(e, urllib.error.HTTPError) else 0
                time.sleep(min(60, max(retry_after, 2 ** (attempt + 1))))
        if last is not None:
            label=f"HTTP {last.code}" if isinstance(last,urllib.error.HTTPError) else type(last).__name__
            atomic(state_p, json.dumps({"schema":SCHEMA,"locale":locale,"status":"paused","translated":len(pack),"remaining":len(todo),"error":label}, indent=2))
            raise SystemExit(f"Batch paused safely after {len(pack)} strings: {label}")
        # The response was verified inside the retry loop before reaching here.
        # When this extends an already reviewed pack, carry approvals only for
        # frozen batches whose membership and translations did not change.
        old_hash=sha(pack_p.read_bytes()) if pack_p.exists() else None
        old_count=len(stable_review_items(pack))
        previous_evidence=[json.loads(x) for x in ev_p.read_text("utf-8").splitlines() if x] if ev_p.exists() else []
        pack.update(out); atomic(pack_p,json.dumps(pack,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
        new_hash=sha(pack_p.read_bytes())
        generation_record={"schema":SCHEMA,"kind":"generation","provider":provider_name,"batch":bid,"locale":locale,"model":model,"source_sha256":sha(json.dumps(batch,ensure_ascii=False).encode()),"output_sha256":sha(json.dumps(out,ensure_ascii=False,sort_keys=True).encode()),"at":int(time.time())}
        if old_hash and previous_evidence:
            new_count=len(stable_review_items(pack))
            changed_batches=appended_key_batches(old_count,new_count,batch_size)
            rebased=rebase_unchanged_reviews(previous_evidence,old_hash,new_hash,changed_batches,batch_size)
            rewrite_review_evidence(ev_p,previous_evidence,rebased,[generation_record])
        else:
            with ev_p.open("a",encoding="utf-8") as f: f.write(json.dumps(generation_record)+"\n")
        todo=sorted((k for k in keys if k not in pack),key=lambda value:(len(value),value)); batches+=1
        atomic(state_p,json.dumps({"schema":SCHEMA,"locale":locale,"status":"generated" if not todo else "in_progress","translated":len(pack),"remaining":len(todo)},indent=2)+"\n")
        print(f"{locale}: {len(pack)}/{len(keys)} translated",flush=True)
        if delay > 0 and todo:
            time.sleep(delay)

def review(locale: str, batch_size: int, limit: int, delay: float = 0, review_provider: str = "m2m100"):
    d, pack_p, state_p, ev_p=paths(locale); pack=load_json(pack_p,{})
    errs=validate_map(locale,pack,complete=True)
    if errs: raise SystemExit("Cannot review incomplete/invalid pack: "+errs[0])
    if review_provider in ("m2m100","multilingual"):
        glossary_corrections=apply_glossary_label_corrections(locale,pack)
        if glossary_corrections:
            old_hash=sha(pack_p.read_bytes())
            old_items=stable_review_items(pack)
            key_batches={key:index//batch_size for index,(key,_) in enumerate(old_items)}
            changed_batches={key_batches[key] for key in glossary_corrections}
            previous_evidence=[json.loads(x) for x in ev_p.read_text("utf-8").splitlines() if x] if ev_p.exists() else []
            pack.update(glossary_corrections)
            atomic(pack_p,json.dumps(pack,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
            new_hash=sha(pack_p.read_bytes())
            rebased=rebase_unchanged_reviews(previous_evidence,old_hash,new_hash,changed_batches,batch_size)
            correction={"schema":SCHEMA,"kind":"terminology_correction","provider":"deterministic-local-glossary","locale":locale,"old_pack_sha256":old_hash,"pack_sha256":new_hash,"corrections":len(glossary_corrections),"changedBatches":sorted(changed_batches),"glossaryFile":"localization/glossary/seed.json","at":int(time.time())}
            rewrite_review_evidence(ev_p,previous_evidence,rebased,[correction])
        terms=glossary_qa(locale,pack)
        if terms["checked"]<=0 or terms["violations"]:
            raise SystemExit(f'Local review blocked by glossary: checked={terms["checked"]}, violations={terms["violations"]}')
    pack_hash=sha(pack_p.read_bytes())
    evidence=[json.loads(x) for x in ev_p.read_text("utf-8").splitlines() if x] if ev_p.exists() else []
    current_reviews=[e for e in evidence if valid_review_evidence(e,pack_hash,batch_size)]
    rewrite_review_evidence(ev_p,evidence,current_reviews)
    evidence=[item for item in evidence if item.get("kind")!="review"]+current_reviews
    reviewed={e["batch"] for e in current_reviews}
    # Keep review-batch membership deterministic across corrections while grouping
    # similarly sized inputs.  The immutable English source key is the sort key;
    # sorting by the translated value would move items after a correction and make
    # otherwise valid resumable evidence refer to a different batch.
    items=stable_review_items(pack)
    batches=[items[i:i+batch_size] for i in range(0,len(items),batch_size)]
    system=f"""Act as an independent AI localization QA specialist for {LOCALES[locale]}. Check exact meaning, regional
naturalness, tone, medical/legal/privacy/safety fidelity, placeholders and markup. Return JSON {{"approved":true,
"issues":[]}} only if every item is safe; otherwise approved false with objects containing key and corrected value."""
    done=0; corrections_made=False
    local_reviewer=(M2M100ReviewProvider(locale) if review_provider=="m2m100" else
                    MultilingualReviewProvider(locale) if review_provider=="multilingual" else None)
    for i,b in enumerate(batches):
        if i in reviewed: continue
        if limit>0 and done>=limit: break
        if local_reviewer:
            result=(multilingual_review_batch(dict(b),local_reviewer) if review_provider=="multilingual"
                    else local_review_batch(dict(b),local_reviewer))
            if not result["approved"]:
                details=", ".join(f"{key!r}={result['scores'][key]:.3f}" for key in result["failures"][:20])
                raise SystemExit(f"Local review batch {i} failed semantic threshold for {len(result['failures'])} item(s); no unsafe correction applied: {details}")
            semantic_scores=[score for key,score in result["scores"].items()
                             if key not in result["overrideApprovals"]]
            achieved=min(semantic_scores) if semantic_scores else 1.0
            average=sum(semantic_scores)/len(semantic_scores) if semantic_scores else 1.0
            override_items=result["overrideApprovals"]
            evidence_fields=local_evidence_fields(local_reviewer,result)
            if result["corrections"]:
                correction_errors=validate_map(locale,result["corrections"])
                if correction_errors: raise SystemExit(f"Local review batch {i} proposed unsafe correction: {correction_errors[0]}")
                old_hash=sha(pack_p.read_bytes()); pack.update(result["corrections"])
                atomic(pack_p,json.dumps(pack,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
                new_hash=sha(pack_p.read_bytes())
                correction_record={"schema":SCHEMA,"kind":"review_correction",**evidence_fields,"batch":i,"batchSize":batch_size,"locale":locale,"old_pack_sha256":old_hash,"pack_sha256":new_hash,"corrections":len(result["corrections"]),"minimumScore":result["minimum"],"achievedMinimum":achieved,"overrideItems":override_items,"at":int(time.time())}
                approval_record={"schema":SCHEMA,"kind":"review",**evidence_fields,"batch":i,"batchSize":batch_size,"locale":locale,"pack_sha256":new_hash,"approved":True,"minimumScore":result["minimum"],"achievedMinimum":achieved,"averageScore":average,"overrideItems":override_items,"glossaryFile":"localization/glossary/seed.json","glossaryViolations":0,"at":int(time.time())}
                latest_evidence=[json.loads(x) for x in ev_p.read_text("utf-8").splitlines() if x]
                rebased=rebase_unchanged_reviews(latest_evidence,old_hash,new_hash,i,batch_size)
                rewrite_review_evidence(ev_p,latest_evidence,[*rebased,approval_record],[correction_record])
                corrections_made=True; done+=1
                print(f"{locale}: local review corrected {len(result['corrections'])} item(s) in batch {i}",flush=True)
                if limit>0:
                    print(f"{locale}: bounded correction sweep checkpoint saved",flush=True)
                    return
                print(f"{locale}: correction accepted; resuming with unchanged approvals preserved",flush=True)
                pack_hash=new_hash
                continue
            with ev_p.open("a",encoding="utf-8") as f:f.write(json.dumps({"schema":SCHEMA,"kind":"review",**evidence_fields,"batch":i,"batchSize":batch_size,"locale":locale,"pack_sha256":pack_hash,"approved":True,"minimumScore":result["minimum"],"achievedMinimum":achieved,"averageScore":average,"overrideItems":override_items,"glossaryFile":"localization/glossary/seed.json","glossaryViolations":0,"at":int(time.time())})+"\n")
            done+=1; print(f"{locale}: local review {len(reviewed)+done}/{len(batches)}",flush=True)
            continue
        last=None
        for attempt in range(5):
            try:
                out,model=call(system,{"schema":SCHEMA,"locale":locale,"items":dict(b)})
                if not isinstance(out.get("approved"), bool) or not isinstance(out.get("issues"), list):
                    raise ValueError("invalid review response")
                last=None
                break
            except (urllib.error.URLError, TimeoutError, KeyError, ValueError, json.JSONDecodeError) as e:
                last=e
                retryable = not isinstance(e, urllib.error.HTTPError) or e.code == 429 or 500 <= e.code < 600
                if not retryable or attempt == 4: break
                retry_after = int(e.headers.get("Retry-After", "0")) if isinstance(e, urllib.error.HTTPError) else 0
                time.sleep(min(60, max(retry_after, 2 ** (attempt + 1))))
        if last is not None:
            label=f"HTTP {last.code}" if isinstance(last,urllib.error.HTTPError) else type(last).__name__
            raise SystemExit(f"Review batch {i} paused safely: {label}")
        if out.get("approved") is not True or out.get("issues"):
            batch_keys={k for k,_ in b}
            corrections=issue_corrections(out,batch_keys)
            reported_keys={issue.get("key") for issue in out.get("issues",[])
                           if isinstance(issue,dict) and issue.get("key") in batch_keys}
            if not reported_keys or reported_keys-corrections.keys():
                correction_system=f"""You are the correction specialist for {LOCALES[locale]}. The independent QA
review rejected one or more translations. Return ONLY JSON {{"corrections":{{"exact English key":"complete corrected translation"}}}}.
Correct every reported issue. Preserve placeholders, URLs, Markdown/HTML/code tokens, newlines, HolySteps and emoji exactly.
Preserve medical, consent, privacy, legal and safety meaning; use the requested regional language. Never omit a key that
needs correction and never return commentary."""
                correction_out,model=call(correction_system,{"schema":SCHEMA,"locale":locale,
                    "items":dict(b),"review_issues":out.get("issues",[])})
                proposed=correction_out.get("corrections",{})
                if not isinstance(proposed,dict):
                    raise SystemExit(f"Review batch {i} correction specialist returned an invalid response")
                corrections.update({k:v for k,v in proposed.items() if k in batch_keys and isinstance(v,str) and v.strip()})
                if not corrections or (reported_keys and reported_keys-corrections.keys()):
                    raise SystemExit(f"Review batch {i} correction specialist returned no safe corrections")
            correction_errors=validate_map(locale,corrections)
            repair_attempt=0
            while correction_errors and repair_attempt<3:
                repair_system=f"""You are the safety repair specialist for {LOCALES[locale]}. A proposed localization
correction failed deterministic validation. Return ONLY JSON {{"corrections":{{"exact English key":"repaired complete
translation"}}}}. Repair every supplied proposal. The translation must preserve the English key's placeholders, URLs,
Markdown/HTML/code tokens, newline count, HolySteps and emoji exactly while remaining natural and semantically faithful."""
                repaired,model=call(repair_system,{"schema":SCHEMA,"locale":locale,"source_items":dict(b),
                    "unsafe_proposals":corrections,"validation_errors":correction_errors})
                proposed=repaired.get("corrections",{})
                if not isinstance(proposed,dict): break
                corrections.update({k:v for k,v in proposed.items()
                                    if k in batch_keys and isinstance(v,str) and v.strip()})
                correction_errors=validate_map(locale,corrections); repair_attempt+=1
            if correction_errors:
                raise SystemExit(f"Review batch {i} proposed unsafe correction: {correction_errors[0]}")
            old_hash=sha(pack_p.read_bytes())
            pack.update(corrections)
            atomic(pack_p,json.dumps(pack,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
            with ev_p.open("a",encoding="utf-8") as f:f.write(json.dumps({"schema":SCHEMA,"kind":"review_correction","batch":i,"locale":locale,"model":model,"old_pack_sha256":old_hash,"pack_sha256":sha(pack_p.read_bytes()),"corrections":len(corrections),"at":int(time.time())})+"\n")
            corrections_made=True; done+=1
            print(f"{locale}: review corrected {len(corrections)} item(s) in batch {i}",flush=True)
            if delay > 0: time.sleep(delay)
            continue
        with ev_p.open("a",encoding="utf-8") as f:f.write(json.dumps({"schema":SCHEMA,"kind":"review","batch":i,"locale":locale,"model":model,"pack_sha256":sha(pack_p.read_bytes()),"approved":True,"at":int(time.time())})+"\n")
        done+=1; print(f"{locale}: review {len(reviewed)+done}/{len(batches)}",flush=True)
        if delay > 0 and len(reviewed)+done < len(batches):
            time.sleep(delay)
    if corrections_made and not local_reviewer:
        if limit>0:
            print(f"{locale}: bounded correction sweep checkpoint saved",flush=True)
            return
        print(f"{locale}: correction sweep complete; restarting review against corrected pack",flush=True)
        review(locale,batch_size,limit,delay,review_provider)

def certify(locale: str, batch_size: int):
    d,pack_p,state_p,ev_p=paths(locale); pack=load_json(pack_p,{})
    errs=validate_map(locale,pack,complete=True)
    if errs: raise SystemExit("NOT CERTIFIED: "+"; ".join(errs[:10]))
    evidence=[json.loads(x) for x in ev_p.read_text("utf-8").splitlines() if x]
    expected=(len(pack)+batch_size-1)//batch_size
    reviews={e["batch"] for e in evidence if valid_review_evidence(e,sha(pack_p.read_bytes()),batch_size)}
    if reviews != set(range(expected)): raise SystemExit(f"NOT CERTIFIED: {expected-len(reviews)} current-pack review batches missing")
    terminology=glossary_qa(locale,pack)
    if terminology["checked"] <= 0 or terminology["violations"]:
        raise SystemExit(f'NOT CERTIFIED: glossary checked={terminology["checked"]}, violations={terminology["violations"]}')
    cert={"schema":SCHEMA,"locale":locale,"pack_sha256":sha(pack_p.read_bytes()),"required_keys_sha256":sha(REQUIRED.read_bytes()),"strings":len(pack),"review_batches":expected,"terminology":terminology,"certified_at":int(time.time())}
    atomic(d/"certificate.json",json.dumps(cert,indent=2)+"\n"); print(json.dumps(cert))

def main():
    ap=argparse.ArgumentParser(); ap.add_argument("action",choices=["generate","validate","review","certify"]); ap.add_argument("locale",choices=LOCALES); ap.add_argument("--batch-size",type=int,default=40); ap.add_argument("--limit",type=int,default=0); ap.add_argument("--delay",type=float,default=0,help="seconds to pause between accepted generation batches"); ap.add_argument("--provider",choices=["gemini","marian"],default="marian",help="generation provider; default is fully local Marian"); ap.add_argument("--review-provider",choices=["m2m100","multilingual","gemini"],default="m2m100",help="independent review provider; multilingual scores source/target directly and uses M2M100 only for low-scoring repairs")
    a=ap.parse_args()
    if a.action=="generate": generate(a.locale,a.batch_size,a.limit,a.delay,a.provider)
    elif a.action=="review": review(a.locale,a.batch_size,a.limit,a.delay,a.review_provider)
    elif a.action=="certify": certify(a.locale,a.batch_size)
    else:
        errs=validate_map(a.locale,load_json(paths(a.locale)[1],{}),complete=True)
        print("valid" if not errs else "\n".join(errs)); raise SystemExit(bool(errs))
if __name__=="__main__":
    try: main()
    except KeyboardInterrupt: raise SystemExit("Interrupted safely; every accepted batch remains resumable.")
