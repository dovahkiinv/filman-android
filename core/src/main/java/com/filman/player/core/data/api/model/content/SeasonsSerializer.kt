package com.filman.player.core.data.api.model.content

import android.util.Log
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.*

object SeasonsSerializer : KSerializer<Map<String, List<SeriesEpisodeView>>> {
    private val delegateSerializer = MapSerializer(String.serializer(), ListSerializer(SeriesEpisodeView.serializer()))
    override val descriptor: SerialDescriptor = delegateSerializer.descriptor

    override fun deserialize(decoder: Decoder): Map<String, List<SeriesEpisodeView>> {
        val input = decoder as? JsonDecoder ?: return emptyMap()
        val element = input.decodeJsonElement()

        return try {
            when (element) {
                is JsonObject -> {
                    // Standardowy przypadek: mapa sezonów { "1": [...], "2": [...] }
                    input.json.decodeFromJsonElement(delegateSerializer, element)
                }
                is JsonArray -> {
                    // API zwróciło [], co może oznaczać brak danych LUB płaską listę odcinków
                    val episodes = input.json.decodeFromJsonElement(ListSerializer(SeriesEpisodeView.serializer()), element)
                    if (episodes.isEmpty()) {
                        emptyMap()
                    } else {
                        // Jeśli to nie jest pusta lista, grupujemy odcinki w sezony
                        episodes.groupBy { it.season.toString() }
                    }
                }
                else -> emptyMap()
            }
        } catch (e: Exception) {
            Log.e("FILMAN_API", "Error deserializing seasons: ${e.message}")
            emptyMap()
        }
    }

    override fun serialize(encoder: Encoder, value: Map<String, List<SeriesEpisodeView>>) {
        encoder.encodeSerializableValue(delegateSerializer, value)
    }
}
