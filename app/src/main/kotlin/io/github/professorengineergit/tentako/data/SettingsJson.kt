package io.github.professorengineergit.tentako.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Settings as a JSON file, so they can be moved to another phone. No Android in here, so it can
 * be tested on its own; reading and writing the preference files is in [SettingsBackup].
 *
 * Each preference keeps its type, because the preference files tell Int, Long and Float apart:
 * `{"format": "tentako-settings", "version": 1, "files": {"settings": {"undoSeconds": {"int": 5}}}}`.
 */
object SettingsJson {
    const val FORMAT = "tentako-settings"
    const val VERSION = 1

    /** Preference files that hold settings, and keys in them that are history rather than choices. */
    val FILES: Map<String, Set<String>> = mapOf(
        "settings" to emptySet(),
        "issues" to setOf("recent"),
        "pulls_settings" to emptySet(),
        "actions_settings" to emptySet(),
        "repos_settings" to emptySet(),
        "people_settings" to emptySet(),
    )

    class BadFile(message: String) : Exception(message)

    private val json = Json { prettyPrint = true }

    /** Keeps only the files and keys that are settings, with values of a type preferences can hold. */
    fun select(files: Map<String, Map<String, Any?>>, allowed: Map<String, Set<String>> = FILES): Map<String, Map<String, Any>> =
        files.filterKeys { it in allowed }.mapValues { (file, values) ->
            val skip = allowed.getValue(file)
            values.filter { (key, value) -> key !in skip && value != null && typeOf(value) != null }.mapValues { it.value!! }
        }.filterValues { it.isNotEmpty() }

    fun encode(files: Map<String, Map<String, Any?>>, allowed: Map<String, Set<String>> = FILES): String {
        val chosen = select(files, allowed)
        val root = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("files", JsonObject(chosen.toSortedMap().mapValues { (_, values) ->
                JsonObject(values.toSortedMap().mapValues { (_, value) -> wrap(value) })
            }))
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    /** Reads a file written by [encode]. Unknown files, keys or types are skipped; a foreign file throws [BadFile]. */
    fun decode(text: String, allowed: Map<String, Set<String>> = FILES): Map<String, Map<String, Any>> {
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: throw BadFile("not JSON")
        if ((root["format"] as? JsonPrimitive)?.contentOrNull != FORMAT) throw BadFile("not a settings file")
        val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: throw BadFile("no version")
        if (version > VERSION) throw BadFile("newer version $version")
        val files = root["files"] as? JsonObject ?: throw BadFile("no files")
        val read = files.mapValues { (_, values) ->
            (values as? JsonObject)?.mapNotNull { (key, value) -> unwrap(value)?.let { key to it } }?.toMap().orEmpty()
        }
        return select(read, allowed)
    }

    private fun typeOf(value: Any): String? = when (value) {
        is Boolean -> "bool"
        is Int -> "int"
        is Long -> "long"
        is Float -> "float"
        is String -> "string"
        is Set<*> -> if (value.all { it is String }) "strings" else null
        else -> null
    }

    private fun wrap(value: Any): JsonObject = buildJsonObject {
        when (value) {
            is Boolean -> put("bool", value)
            is Int -> put("int", value)
            is Long -> put("long", value)
            is Float -> put("float", value)
            is String -> put("string", value)
            is Set<*> -> put("strings", JsonArray(value.map { JsonPrimitive(it as String) }.sortedBy { it.content }))
        }
    }

    private fun unwrap(element: Any): Any? {
        val single = (element as? JsonObject)?.entries?.singleOrNull() ?: return null
        val (type, value) = single
        val primitive = value as? JsonPrimitive
        return when (type) {
            "bool" -> primitive?.booleanOrNull
            "int" -> primitive?.intOrNull
            "long" -> primitive?.longOrNull
            "float" -> primitive?.floatOrNull
            "string" -> primitive?.takeIf { it.isString }?.content
            "strings" -> (value as? JsonArray)?.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: return null }?.toSet()
            else -> null
        }
    }
}
