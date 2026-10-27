package org.disasterrelieveassistant.sync.protocol

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.Cbor
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.location.LocationRecord

/** Berichten van het sync-protocol (design D5), CBOR-gecodeerd binnen het versleutelde kanaal. */
@Serializable
sealed class Msg

/** Per uurblok een korte hash van de event-id's, plus de tijd van de nieuwste locatie per lid. */
@Serializable @SerialName("sum")
class Summary(val buckets: Map<Long, String>, val locations: Map<String, Long>) : Msg()

/** Prefixen van de event-id's in een blok dat bij de peer anders is. */
@Serializable @SerialName("ids")
class IdList(val bucket: Long, val ids: List<String>) : Msg()

@Serializable @SerialName("idsEnd")
class IdListsEnd : Msg()

@Serializable @SerialName("ev")
class Events(val events: List<Event>) : Msg()

@Serializable @SerialName("evEnd")
class EventsEnd : Msg()

@Serializable @SerialName("loc")
class Locations(val records: List<LocationRecord>) : Msg()

@Serializable
class ChunkId(val hash: String, val index: Int)

@Serializable @SerialName("want")
class BlobWant(val wants: List<ChunkId>) : Msg()

@Serializable @SerialName("chunk")
class Chunk(val hash: String, val index: Int, val data: ByteArray) : Msg()

/** Afsluiting van het antwoord op een [BlobWant]: welke delen de peer niet heeft. */
@Serializable @SerialName("wantDone")
class WantDone(val missing: List<ChunkId>) : Msg()

/** Deze kant heeft niets meer te vragen. */
@Serializable @SerialName("done")
class Done : Msg()

@OptIn(ExperimentalSerializationApi::class)
object MsgCodec {
    private val cbor = Cbor { ignoreUnknownKeys = true }
    fun encode(m: Msg): ByteArray = cbor.encodeToByteArray(Msg.serializer(), m)
    fun decode(b: ByteArray): Msg = cbor.decodeFromByteArray(Msg.serializer(), b)
}
