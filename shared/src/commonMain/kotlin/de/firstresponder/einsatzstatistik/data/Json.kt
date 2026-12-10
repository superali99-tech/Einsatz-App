package de.firstresponder.einsatzstatistik.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/*
 * Kleine Hilfen rund um JSON, damit sich der Code ähnlich liest wie mit org.json,
 * aber auf Android und iPhone gleich funktioniert.
 */

/** Liest ein JSON-Objekt; wirft eine Ausnahme bei ungültigem Inhalt. */
fun jsonObjekt(text: String): JsonObject =
    Json.parseToJsonElement(text) as? JsonObject ?: throw IllegalArgumentException("Kein JSON-Objekt")

private fun JsonObject.wert(name: String): JsonPrimitive? =
    (this[name] as? JsonPrimitive)?.takeUnless { it is JsonNull }

/** Text eines Feldes; fehlt es oder ist es null, dann "". Zahlen werden als Text geliefert. */
fun JsonObject.text(name: String): String = wert(name)?.content.orEmpty()

fun JsonObject.zahlLong(name: String, sonst: Long): Long {
    val t = wert(name)?.content ?: return sonst
    return t.toLongOrNull() ?: t.toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }?.toLong() ?: sonst
}

fun JsonObject.zahlInt(name: String, sonst: Int): Int = zahlLong(name, sonst.toLong()).toInt()

fun JsonObject.zahlDouble(name: String): Double? =
    wert(name)?.content?.toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }

fun JsonObject.wahr(name: String, sonst: Boolean): Boolean = wert(name)?.booleanOrNull ?: sonst

fun JsonObject.objekt(name: String): JsonObject? = this[name] as? JsonObject

fun JsonObject.liste(name: String): JsonArray? = this[name] as? JsonArray

/** Alle Objekte einer Liste (andere Einträge werden übersprungen). */
fun JsonArray?.objekte(): List<JsonObject> = this?.filterIsInstance<JsonObject>().orEmpty()

/** Alle Texte einer Liste (null wird zu ""). */
fun JsonArray?.texte(): List<String> = this?.map { (it as? JsonPrimitive)?.takeUnless { p -> p is JsonNull }?.content.orEmpty() }.orEmpty()

fun JsonElement?.istObjekt(): Boolean = this is JsonObject
