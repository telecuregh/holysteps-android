import importlib.util
import math
import sys
import tempfile
import unittest
from pathlib import Path

MODULE = Path(__file__).resolve().parents[1] / "i18n_pipeline.py"
SPEC = importlib.util.spec_from_file_location("hs_i18n_pipeline", MODULE)
pipeline = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = pipeline
SPEC.loader.exec_module(pipeline)


class LocalProviderTests(unittest.TestCase):
    def test_every_target_has_small_opus_model_mapping(self):
        self.assertEqual(set(pipeline.LOCALES), set(pipeline.MARIAN_MODELS))
        self.assertTrue(all(v.startswith("Helsinki-NLP/opus-mt-") for v in pipeline.MARIAN_MODELS.values()))
        self.assertEqual(pipeline.MARIAN_MODELS["es-419"], pipeline.MARIAN_MODELS["es-ES"])
        self.assertEqual(
            pipeline.MARIAN_MODELS["pt-BR"],
            "Helsinki-NLP/opus-mt-tc-big-en-pt",
        )
        self.assertNotIn(pipeline.M2M100_MODEL, set(pipeline.MARIAN_MODELS.values()))
        self.assertEqual(set(pipeline.LOCALES), set(pipeline.M2M_LANG))

    def test_protected_tokens_and_newlines_are_byte_exact(self):
        source = "🙏 HolySteps: Next {0}\nOpen https://example.com/a and `code` <b>now</b> 👩🏾‍⚕️"
        seen = []
        def fake(value):
            seen.append(value)
            return "DE[" + value + "]"
        translated = pipeline.translate_preserving(source, fake)
        self.assertEqual(pipeline.signatures(source), pipeline.signatures(translated))
        for token in ("🙏", "HolySteps", "{0}", "\n", "https://example.com/a", "`code`", "<b>", "</b>", "👩", "🏾", "‍", "⚕", "️"):
            self.assertIn(token, translated)
        self.assertNotIn("HolySteps", "".join(seen))
        self.assertNotIn("{0}", "".join(seen))

    def test_batched_translation_preserves_each_layout_and_order(self):
        calls=[]
        sources=["🙏 Start {0}\nNow", "HolySteps <b>walk</b> 👩🏾‍⚕️"]
        def fake_many(prose):
            calls.append(prose)
            return ["DE["+value+"]" for value in prose]
        translated=pipeline.translate_many_preserving(sources,fake_many)
        self.assertEqual(1,len(calls))
        self.assertEqual([pipeline.signatures(value) for value in sources],
                         [pipeline.signatures(value) for value in translated])
        self.assertIn("🙏",translated[0]); self.assertIn("{0}",translated[0])
        self.assertIn("HolySteps",translated[1]); self.assertIn("👩🏾‍⚕️",translated[1])

    def test_batched_translation_rejects_wrong_cardinality_or_blank_output(self):
        with self.assertRaisesRegex(ValueError,"missing, extra, or blank"):
            pipeline.translate_many_preserving(["One","Two"],lambda _values:["Eins"])
        with self.assertRaisesRegex(ValueError,"missing, extra, or blank"):
            pipeline.translate_many_preserving(["One"],lambda _values:[""])

    def test_length_sorted_batches_restore_stable_original_indexes(self):
        chunks=list(pipeline.length_sorted_batches(["longest", "x", "medium"],2))
        self.assertEqual([([1,2],["x","medium"]),([0],["longest"])],chunks)
        restored=[None]*3
        for indexes,values in chunks:
            for index,value in zip(indexes,values): restored[index]="T:"+value
        self.assertEqual(["T:longest","T:x","T:medium"],restored)

    def test_decoder_budget_is_dynamic_and_capped(self):
        class Mask:
            def __init__(self,value): self.value=value
            def sum(self,dim): return self
            def max(self): return self
            def item(self): return self.value
        self.assertEqual(35,pipeline.decoder_token_budget({"attention_mask":Mask(5)}))
        self.assertEqual(512,pipeline.decoder_token_budget({"attention_mask":Mask(500)}))

    def test_validation_rejects_changed_placeholder_or_markup(self):
        bad = {"Open {0} <b>now</b>": "Öffne {1} jetzt"}
        errors = pipeline.validate_map("de", bad)
        self.assertTrue(any("placeholder/markup/newline mismatch" in e for e in errors))

    def test_review_issue_field_variants_become_safe_corrections(self):
        result = {"issues": [
            {"key": "Prayer", "suggested_translation": "Gebet"},
            {"key": "Unknown", "corrected": "must not escape batch"},
        ]}
        self.assertEqual(
            pipeline.issue_corrections(result, {"Prayer"}),
            {"Prayer": "Gebet"},
        )

    def test_import_does_not_load_torch_or_transformers(self):
        self.assertNotIn("transformers", sys.modules)
        self.assertNotIn("torch", sys.modules)

    def test_marian_evidence_is_distinguished_from_gemini(self):
        source = Path(MODULE).read_text("utf-8")
        self.assertIn('"provider":provider_name', source)
        self.assertIn("model_evidence", source)

    def test_local_roundtrip_review_never_needs_gemini(self):
        class Fake:
            locale = "de"
            def backtranslate(self, value):
                return {"Geh spazieren": "Take a walk", "Schlecht": "Wrong", "Mach einen Spaziergang": "Take a walk"}[value]
            def correction(self, source):
                return "Mach einen Spaziergang"
        old_call = pipeline.call
        pipeline.call = lambda *_a, **_k: self.fail("Gemini must not be called")
        try:
            result = pipeline.local_review_batch({"Take a walk": "Geh spazieren"}, Fake())
            self.assertTrue(result["approved"])
            repaired = pipeline.local_review_batch({"Take a walk": "Schlecht"}, Fake())
            self.assertTrue(repaired["approved"])
            self.assertEqual("Mach einen Spaziergang", repaired["corrections"]["Take a walk"])
        finally:
            pipeline.call = old_call

    def test_multilingual_review_uses_roundtrip_to_adjudicate_short_false_negative(self):
        class Semantic:
            def score_many(self, _pairs): return [0.62]
        class Fake:
            locale = "es-419"
            semantic = Semantic()
            def roundtrip_score_many(self, sources, _translations):
                if sources: self.assert_sources = sources
                return ["Active minutes"], [0.91]
            def correction_many(self, _sources):
                raise AssertionError("an independently approved translation must not be replaced")
        fake=Fake()
        result=pipeline.multilingual_review_batch({"Active minutes":"Minutos activos"},fake)
        self.assertTrue(result["approved"])
        self.assertEqual({"Active minutes":"Minutos activos"},result["fallbackApprovals"])
        self.assertEqual(["Active minutes"],fake.assert_sources)

    def test_multilingual_review_repairs_values_rejected_by_both_semantic_gates(self):
        class Semantic:
            calls = 0
            def score_many(self, _pairs):
                self.calls += 1
                return [0.2] if self.calls == 1 else [0.9]
        class Fake:
            locale = "es-419"
            semantic = Semantic()
            def roundtrip_score_many(self, sources, _translations):
                return (["daily memories"],[0.2]) if sources else ([],[])
            def correction_many(self, sources):
                if sources != ["Daily reminder"]: raise AssertionError(sources)
                return ["Recordatorio diario"]
        result=pipeline.multilingual_review_batch({"Daily reminder":"Recuerdos diarios"},Fake())
        self.assertTrue(result["approved"])
        self.assertEqual("Recordatorio diario",result["corrections"]["Daily reminder"])

    def test_curated_short_label_can_pass_when_roundtrip_embeddings_cannot(self):
        class Fake:
            locale = "de"
            def backtranslate(self, _value): return "unrelated"
            def correction(self, _source): return "also unrelated"
            def score(self, _source, _roundtrip): return 0.2
        result=pipeline.local_review_batch({"AI":"KI"},Fake())
        self.assertTrue(result["approved"])
        self.assertEqual({"AI":"KI"},result["overrideApprovals"])

    def test_canonical_glossary_label_cannot_be_replaced_by_reviewer(self):
        class Fake:
            locale = "es-419"
            def backtranslate(self, _value): return "unrelated"
            def correction(self, _source): return "El Wellness"
            def score(self, _source, _roundtrip): return 0.2
        result=pipeline.local_review_batch({"Wellness":"bienestar"},Fake())
        self.assertTrue(result["approved"])
        self.assertEqual({},result["corrections"])
        self.assertEqual({"Wellness":"bienestar"},result["overrideApprovals"])

    def test_curated_short_label_is_applied_before_review(self):
        self.assertEqual({"Rows":"Rudern","When":"Wann"},
                         pipeline.apply_glossary_label_corrections(
                             "de",{"Rows":"Reihen","When":"Wenn"}))

    def test_local_review_evidence_gate_rejects_missing_semantic_fields(self):
        base = {"kind":"review","approved":True,"provider":"m2m100","pack_sha256":"abc","batch":0}
        self.assertFalse(pipeline.valid_review_evidence(base,"abc"))
        base.update({"method":"round-trip-semantic","minimumScore":.68,"achievedMinimum":.8,
                     "glossaryFile":"localization/glossary/seed.json","glossaryViolations":0,
                     "model":"facebook/m2m100_418M@revision",
                     "semanticModel":"sentence-transformers/all-MiniLM-L6-v2@main",
                     "roundtrip_set_sha256":"def"})
        self.assertTrue(pipeline.valid_review_evidence(base,"abc"))
        self.assertFalse(pipeline.valid_review_evidence({**base,"provider":"gemini"},"abc"))
        self.assertFalse(pipeline.valid_review_evidence({**base,"minimumScore":0.1},"abc"))
        self.assertFalse(pipeline.valid_review_evidence({**base,"achievedMinimum":math.nan},"abc"))
        self.assertFalse(pipeline.valid_review_evidence({**base,"model":"unrelated@revision"},"abc"))
        self.assertFalse(pipeline.valid_review_evidence({**base,"semanticModel":"unrelated@revision"},"abc"))
        self.assertFalse(pipeline.valid_review_evidence({**base,"batchSize":20},"abc",40))
        self.assertTrue(pipeline.valid_review_evidence({**base,"locale":"de","overrideItems":{"AI":"KI"}},"abc"))
        self.assertFalse(pipeline.valid_review_evidence({**base,"locale":"de","overrideItems":{"AI":"AI"}},"abc"))

    def test_multilingual_evidence_requires_auditable_roundtrip_fallback(self):
        base={"kind":"review","approved":True,"provider":"multilingual","pack_sha256":"abc","batch":0,
              "batchSize":80,"method":"direct-cross-lingual-semantic","minimumScore":.68,"achievedMinimum":.8,
              "glossaryFile":"localization/glossary/seed.json","glossaryViolations":0,
              "model":"sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2@revision",
              "correctionModel":"facebook/m2m100_418M@revision","correctionModelInvoked":True,
              "roundtripFallbackModel":"facebook/m2m100_418M@revision",
              "roundtripFallbackSemanticModel":"sentence-transformers/all-MiniLM-L6-v2@revision",
              "roundtripFallbackItems":2,"roundtripFallbackMinimum":.68,
              "roundtripFallbackSetSha256":"fallback","scoredItems":80,
              "semantic_set_sha256":"direct","overrideItems":{}}
        self.assertTrue(pipeline.valid_review_evidence(base,"abc",80))
        self.assertFalse(pipeline.valid_review_evidence({**base,"roundtripFallbackSetSha256":""},"abc",80))
        self.assertFalse(pipeline.valid_review_evidence({**base,"roundtripFallbackSemanticModel":"unrelated@revision"},"abc",80))

    def test_review_rebase_preserves_only_unchanged_valid_batches(self):
        common={"kind":"review","approved":True,"provider":"m2m100","pack_sha256":"old",
                "batchSize":40,"method":"round-trip-semantic","minimumScore":.68,"achievedMinimum":.8,
                "glossaryFile":"localization/glossary/seed.json","glossaryViolations":0,
                "model":"facebook/m2m100_418M@revision",
                "semanticModel":"sentence-transformers/all-MiniLM-L6-v2@revision",
                "roundtrip_set_sha256":"roundtrip"}
        rebased=pipeline.rebase_unchanged_reviews(
            [{**common,"batch":0},{**common,"batch":1},{**common,"batch":2,"achievedMinimum":.1}],
            "old","new",1,40)
        self.assertEqual([0],[item["batch"] for item in rebased])
        self.assertEqual("new",rebased[0]["pack_sha256"])
        self.assertEqual("old",rebased[0]["rebasedFromPackSha256"])
        self.assertEqual([1],rebased[0]["rebasedAfterBatches"])
        self.assertTrue(pipeline.valid_review_evidence(rebased[0],"new",40))

        multiple=pipeline.rebase_unchanged_reviews(
            [{**common,"batch":0},{**common,"batch":1},{**common,"batch":2}],
            "old","new",{0,2},40)
        self.assertEqual([1],[item["batch"] for item in multiple])
        self.assertEqual([0,2],multiple[0]["rebasedAfterBatches"])

    def test_rewrite_review_evidence_drops_superseded_and_duplicate_approvals(self):
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)/"evidence.jsonl"
            previous=[
                {"kind":"generation","batch":0},
                {"kind":"review","batch":0,"pack_sha256":"old"},
                {"kind":"review","batch":0,"pack_sha256":"new"},
                {"kind":"review_correction","batch":1},
            ]
            current=[{"kind":"review","batch":0,"pack_sha256":"new"},
                     {"kind":"review","batch":0,"pack_sha256":"newer"},
                     {"kind":"review","batch":2,"pack_sha256":"new"}]
            addition={"kind":"terminology_correction","batch":3}
            pipeline.rewrite_review_evidence(path,previous,current,[addition])
            records=[pipeline.json.loads(line) for line in path.read_text().splitlines()]
            self.assertEqual(1,sum(item["kind"]=="generation" for item in records))
            self.assertEqual(1,sum(item["kind"]=="review_correction" for item in records))
            self.assertEqual(1,sum(item["kind"]=="terminology_correction" for item in records))
            reviews=[item for item in records if item["kind"]=="review"]
            self.assertEqual([0,2],[item["batch"] for item in reviews])
            self.assertEqual("newer",reviews[0]["pack_sha256"])

    def test_review_batches_are_stably_source_length_sorted(self):
        pack={"long immutable source":"L", "x":"very long translated value", "medium":"M"}
        items=pipeline.stable_review_items(pack)
        pack["x"]="corrected"
        self.assertEqual([source for source,_ in items],
                         [source for source,_ in pipeline.stable_review_items(pack)])
        batches=[items[i:i+2] for i in range(0,len(items),2)]
        self.assertEqual([["x","medium"],["long immutable source"]],
                         [[source for source,_ in batch] for batch in batches])

    def test_new_platform_keys_are_appended_after_frozen_review_order(self):
        frozen = pipeline.required()[:2]
        pack = {frozen[0]: "A", frozen[1]: "B", "!": "C"}
        ordered = [source for source, _ in pipeline.stable_review_items(pack)]
        self.assertEqual(set(frozen), set(ordered[:2]))
        self.assertEqual("!", ordered[-1])
        self.assertEqual({171}, pipeline.appended_key_batches(13682, 13683, 80))
        self.assertEqual({171, 172}, pipeline.appended_key_batches(13682, 13800, 80))

    def test_glossary_can_deterministically_correct_decorated_labels(self):
        old_load = pipeline.load_json
        pipeline.load_json = lambda path, default: (
            {"terms":[{"id":"health.period","source":"period"}]}
            if path == pipeline.GLOSSARY else {"terms":{"health.period":"Menstruation"}}
        )
        try:
            self.assertEqual(
                {"🌸 Period":"🌸 Menstruation"},
                pipeline.apply_glossary_label_corrections("de",{"🌸 Period":"🌸 Periode"}),
            )
        finally:
            pipeline.load_json = old_load

    def test_unresolved_glossary_terms_block_certification_evidence(self):
        qa = pipeline.glossary_qa("de", {"Prayer": "Andacht", "Your menstrual cycle": "Dein Zyklus"})
        self.assertEqual("localization/glossary/seed.json", qa["glossaryFile"])
        self.assertGreater(qa["checked"], 0)
        self.assertGreater(qa["violations"], 0)

    def test_glossary_enforces_labels_but_only_counts_sentence_occurrences(self):
        old_load = pipeline.load_json
        pipeline.load_json = lambda path, default: (
            {"terms":[{"id":"faith.prayer","source":"prayer"}]}
            if path == pipeline.GLOSSARY else {"terms":{"faith.prayer":"Gebet"}}
        )
        try:
            grammatical = pipeline.glossary_qa("de", {"A prayer for today": "Ein Gebet für heute"})
            self.assertEqual(1, grammatical["occurrenceChecked"])
            self.assertEqual(0, grammatical["enforcedChecked"])
            self.assertEqual(0, grammatical["violations"])
            bad_label = pipeline.glossary_qa("de", {"Prayer": "Andacht"})
            self.assertEqual(1, bad_label["enforcedChecked"])
            self.assertEqual(1, bad_label["violations"])
        finally:
            pipeline.load_json = old_load

    def test_cli_defaults_to_fully_local_review(self):
        source = Path(MODULE).read_text("utf-8")
        self.assertIn('choices=["m2m100","multilingual","gemini"],default="m2m100"', source)
        self.assertIn('choices=["gemini","marian"],default="marian"', source)

    def test_daily_runner_and_workflow_select_local_review_without_gemini_secret(self):
        root = MODULE.parents[1]
        daily = (root / "tools/i18n_daily.py").read_text("utf-8")
        workflow = (root / ".github/workflows/localization.yml").read_text("utf-8")
        self.assertIn('I18N_REVIEW_PROVIDER", "m2m100"', daily)
        self.assertIn('"--review-provider", REVIEW_PROVIDER', daily)
        self.assertIn("I18N_REVIEW_PROVIDER: m2m100", workflow)
        self.assertNotIn("GEMINI_API_KEY", workflow)


if __name__ == "__main__":
    unittest.main()
