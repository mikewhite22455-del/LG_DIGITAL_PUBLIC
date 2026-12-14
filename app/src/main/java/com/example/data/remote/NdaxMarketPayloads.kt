package com.example.data.remote

import org.json.JSONObject
import java.util.Locale

/** Ndax's documented market replies use lower camel case, but older gateways use title case. */
internal fun JSONObject.withNdaxMarketKeys(): JSONObject = JSONObject().also { normalized ->
    keys().forEachRemaining { key ->
        normalized.put(key.lowercase(Locale.US), get(key))
    }
}
