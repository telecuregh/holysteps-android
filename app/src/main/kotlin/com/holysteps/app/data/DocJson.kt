package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType

/**
 * The plain data classes the group screens already use (HabitCircleDoc, ReadingNoteDoc...) to and from the JSON that
 * goes inside a sealed box. Same idea as Firestore's own mapping: every class has a no-argument constructor (all fields
 * have defaults), fields are matched by name, a missing or mistyped field keeps its default. Pure, so it is tested.
 */
object DocJson {
    fun toJson(obj: Any, skip: Set<String> = emptySet()): JSONObject {
        val o = JSONObject()
        for (f in fields(obj.javaClass)) {
            if (f.name in skip) continue
            val v = f.get(obj) ?: continue
            o.put(f.name, encode(v))
        }
        return o
    }

    private fun encode(v: Any): Any = when (v) {
        is String, is Boolean, is Int, is Long, is Double, is Float -> v
        is Enum<*> -> v.name
        is Collection<*> -> JSONArray().also { a -> v.forEach { e -> a.put(if (e == null) JSONObject.NULL else encode(e)) } }
        is Map<*, *> -> JSONObject().also { o -> v.forEach { (k, e) -> if (k != null && e != null) o.put(k.toString(), encode(e)) } }
        else -> toJson(v)
    }

    fun <T> fromJson(o: JSONObject?, clazz: Class<T>, overrides: Map<String, Any?> = emptyMap()): T {
        val inst = clazz.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        for (f in fields(clazz)) {
            if (overrides.containsKey(f.name)) {
                runCatching { f.set(inst, coerce(overrides[f.name], f.type, f.genericType) ?: return@runCatching) }
                continue
            }
            if (o == null || !o.has(f.name) || o.isNull(f.name)) continue
            runCatching { coerce(o.get(f.name), f.type, f.genericType)?.let { f.set(inst, it) } }
        }
        return inst
    }

    private fun fields(c: Class<*>) = c.declaredFields.filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic && !it.name.contains('$') }
        .onEach { it.isAccessible = true }

    private fun coerce(v: Any?, type: Class<*>, generic: java.lang.reflect.Type): Any? {
        if (v == null) return null
        return when {
            type == String::class.java -> v as? String ?: v.toString()
            type == Int::class.javaPrimitiveType || type == Int::class.javaObjectType -> (v as? Number)?.toInt()
            type == Long::class.javaPrimitiveType || type == Long::class.javaObjectType -> (v as? Number)?.toLong()
            type == Double::class.javaPrimitiveType || type == Double::class.javaObjectType -> (v as? Number)?.toDouble()
            type == Float::class.javaPrimitiveType || type == Float::class.javaObjectType -> (v as? Number)?.toFloat()
            type == Boolean::class.javaPrimitiveType || type == Boolean::class.javaObjectType -> v as? Boolean
            type.isEnum -> type.enumConstants?.firstOrNull { (it as Enum<*>).name == v.toString() }
            List::class.java.isAssignableFrom(type) || Collection::class.java.isAssignableFrom(type) -> {
                val el = (generic as? ParameterizedType)?.actualTypeArguments?.firstOrNull()
                val elClass = (el as? Class<*>) ?: ((el as? java.lang.reflect.WildcardType)?.upperBounds?.firstOrNull() as? Class<*>) ?: Any::class.java
                val items = when (v) { is JSONArray -> (0 until v.length()).map { v.opt(it) }; is Collection<*> -> v.toList(); else -> return null }
                val out = items.mapNotNull { e -> if (elClass == Any::class.java) e else coerce(e, elClass, elClass) }
                if (Set::class.java.isAssignableFrom(type)) out.toSet() else out
            }
            Map::class.java.isAssignableFrom(type) -> when (v) {
                is JSONObject -> v.keys().asSequence().associateWith { v.opt(it) }
                is Map<*, *> -> v
                else -> null
            }
            v is JSONObject -> runCatching { fromJson(v, type) }.getOrNull()
            type.isInstance(v) -> v
            else -> null
        }
    }
}
