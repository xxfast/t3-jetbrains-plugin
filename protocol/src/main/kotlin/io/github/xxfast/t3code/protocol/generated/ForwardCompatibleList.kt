// Generated from v0.1.16 by contracts/generate.ts, do not edit.

package io.github.xxfast.t3code.protocol.generated

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray

/**
 * Upstream's `ForwardCompatibleArray` (`baseSchemas.ts`): an element that doesn't decode, a
 * shape this build doesn't know, is dropped instead of failing the whole payload.
 */
public typealias ForwardCompatibleList<T> =
  @Serializable(with = ForwardCompatibleListSerializer::class) List<T>

public class ForwardCompatibleListSerializer<T>(
  private val element: KSerializer<T>,
) : KSerializer<List<T>> {
  private val list: KSerializer<List<T>> = ListSerializer(element)

  override val descriptor: SerialDescriptor = list.descriptor

  override fun deserialize(decoder: Decoder): List<T> {
    val input: JsonDecoder = decoder as JsonDecoder
    val items: List<JsonElement> = input.decodeJsonElement().jsonArray
    return items.mapNotNull { item ->
      // Not only SerializationException: a string read from an object throws
      // IndexOutOfBoundsException from kotlinx's tree decoder.
      try {
        input.json.decodeFromJsonElement(element, item)
      } catch (_: RuntimeException) {
        null
      }
    }
  }

  override fun serialize(encoder: Encoder, value: List<T>) {
    list.serialize(encoder, value)
  }
}
