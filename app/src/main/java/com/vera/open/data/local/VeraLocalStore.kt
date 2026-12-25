package com.vera.open.data.local

import android.content.Context
import com.vera.open.data.model.VeraSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class VeraLocalStore(context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    private val snapshotFile = File(context.filesDir, "vera_state_v1.json")

    fun load(): VeraSnapshot {
        return runCatching {
            if (snapshotFile.exists()) {
                val raw = snapshotFile.readText()
                json.decodeFromString<VeraSnapshot>(raw)
            } else {
                DemoSeedData.defaultSnapshot().also { save(it) }
            }
        }.getOrElse {
            DemoSeedData.defaultSnapshot()
        }
    }

    fun save(snapshot: VeraSnapshot) {
        runCatching {
            snapshotFile.writeText(json.encodeToString(snapshot))
        }
    }

    fun exportPrettyJson(snapshot: VeraSnapshot): String {
        val pretty = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }
        return pretty.encodeToString(snapshot)
    }

    fun reset(): VeraSnapshot {
        val fresh = DemoSeedData.defaultSnapshot()
        save(fresh)
        return fresh
    }
}
