package com.filman.player.core.data.api.model.content

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class ImdbView(
    @SerialName("rate")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val rate: String? = null
)

object FlexibleStringValueSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleStringValue", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        if (!decoder.decodeNotNullMark()) {
            decoder.decodeNull()
            return null
        }

        val input = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val element = input.decodeJsonElement()) {
            JsonNull -> null
            is JsonPrimitive -> element.content
            else -> element.toString()
        }?.trim()?.takeIf { it.isNotEmpty() }
    }

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            encoder.encodeString(value)
        }
    }
}
