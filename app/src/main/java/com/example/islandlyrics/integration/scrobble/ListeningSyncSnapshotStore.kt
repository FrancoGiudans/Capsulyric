package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

internal class ListeningSyncSnapshotStore(context: Context) {
    private val directory = File(context.noBackupFilesDir, "listening_sync/listenbrainz")

    fun read(userName: String): ListeningSnapshot = runCatching {
        val json = JSONObject(file(userName).readFully().toString(Charsets.UTF_8))
        require(json.getInt("version") == 1)
        ListeningSnapshot(
            recent = json.readValue("recent") { value ->
                value.getJSONArray("items").objects { row ->
                    ListeningRecord(row.getJSONObject("track").toTrack(), row.getLong("at"), row.string("msid"))
                }
            },
            totals = json.readValue("totals") { value ->
                ListeningTotals(value.getLong("today"), value.getLong("week"), value.getString("date"))
            },
            allTime = json.readValue("total") { it.getLong("count") },
            charts = ListeningChartRange.entries.mapNotNull { range ->
                json.optJSONObject("charts")?.readValue(range.name) { value ->
                    value.getJSONArray("items").objects { row ->
                        ListeningRank(row.getJSONObject("track").toTrack(), row.getLong("count"))
                    }
                }?.let { range to it }
            }.toMap(),
        )
    }.getOrElse { ListeningSnapshot() }

    fun write(userName: String, snapshot: ListeningSnapshot) {
        val json = JSONObject().put("version", 1)
        json.putValue("recent", snapshot.recent) { records ->
            JSONObject().put("items", JSONArray(records.map { record ->
                JSONObject().put("track", record.track.toJson()).put("at", record.listenedAt)
                    .put("msid", record.recordingMsid)
            }))
        }
        json.putValue("totals", snapshot.totals) { totals ->
            JSONObject().put("today", totals.today).put("week", totals.week).put("date", totals.localDate)
        }
        json.putValue("total", snapshot.allTime) { JSONObject().put("count", it) }
        json.put("charts", JSONObject().apply {
            snapshot.charts.forEach { (range, result) ->
                putValue(range.name, result) { ranks ->
                    JSONObject().put("items", JSONArray(ranks.map { rank ->
                        JSONObject().put("track", rank.track.toJson()).put("count", rank.count)
                    }))
                }
            }
        })
        val file = file(userName)
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
        check(file.readFully().contentEquals(bytes)) { "Could not save the listening history snapshot" }
    }

    fun delete(userName: String) {
        val file = file(userName)
        file.delete()
        val path = file.baseFile.path
        check(!file.baseFile.exists() && !File("$path.bak").exists() && !File("$path.new").exists()) {
            "Could not remove the listening history snapshot"
        }
    }

    private fun file(userName: String): AtomicFile {
        val key = MessageDigest.getInstance("SHA-256").digest(userName.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return AtomicFile(File(directory, "$key.json"))
    }
}

private fun ListeningTrack.toJson(): JSONObject = JSONObject().put("title", title).put("artist", artist)
    .put("album", album).put("mbid", recordingMbid).put("cover", coverUrl)

private fun JSONObject.toTrack() = ListeningTrack(
    getString("title"), getString("artist"), string("album"), string("mbid"), string("cover"),
)

private fun JSONObject.string(key: String): String? = optString(key).takeIf { !isNull(key) && it.isNotEmpty() }

private inline fun <T> JSONArray.objects(transform: (JSONObject) -> T): List<T> =
    List(length()) { transform(getJSONObject(it)) }

private inline fun <T> JSONObject.readValue(key: String, decode: (JSONObject) -> T): ListeningSnapshotValue<T>? =
    optJSONObject(key)?.let { ListeningSnapshotValue(decode(it), it.getLong("updated_at")) }

private inline fun <T> JSONObject.putValue(
    key: String,
    snapshot: ListeningSnapshotValue<T>?,
    encode: (T) -> JSONObject,
) {
    if (snapshot != null) put(key, encode(snapshot.value).put("updated_at", snapshot.updatedAt))
}
