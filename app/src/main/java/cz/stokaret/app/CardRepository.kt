package cz.stokaret.app

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class CardRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("stokaret_cards", Context.MODE_PRIVATE)

    fun load(): List<LoyaltyCard> {
        val raw = prefs.getString("cards", "[]") ?: "[]"
        return runCatching { parseCards(JSONArray(raw), restoreEmbeddedLogos = false) }.getOrDefault(emptyList())
    }

    fun save(cards: List<LoyaltyCard>) {
        prefs.edit().putString("cards", cardsToJson(cards, includeEmbeddedLogos = false).toString()).apply()
    }

    fun exportBackup(cards: List<LoyaltyCard>): String = JSONObject().apply {
        put("app", "StoKaret")
        put("backupVersion", 6)
        put("createdAt", System.currentTimeMillis())
        put("cards", cardsToJson(cards, includeEmbeddedLogos = true))
    }.toString(2)


    fun exportSharedCard(card: LoyaltyCard, ownerName: String): String = JSONObject().apply {
        put("app", "StoKaret")
        put("type", "sharedCard")
        put("cardVersion", 2)
        put("ownerName", ownerName.trim())
        put("card", cardsToJson(listOf(card), includeEmbeddedLogos = true).getJSONObject(0))
    }.toString(2)

    fun importSharedCard(text: String): LoyaltyCard {
        val root = JSONObject(text)
        require(root.optString("app") == "StoKaret" && root.optString("type") == "sharedCard") { "Neplatná sdílená karta StoKaret" }
        val source = root.getJSONObject("card")
        val parsed = parseCards(JSONArray().put(source), restoreEmbeddedLogos = true).first()
        return parsed.copy(id = UUID.randomUUID().toString(), favorite = false, createdAt = System.currentTimeMillis())
    }

    fun importBackup(text: String): List<LoyaltyCard> {
        val root = JSONObject(text)
        require(root.optString("app") in listOf("Stokaret", "StoKaret")) { "Neplatná záloha StoKaret" }
        return parseCards(root.getJSONArray("cards"), restoreEmbeddedLogos = true)
    }

    private fun cardsToJson(cards: List<LoyaltyCard>, includeEmbeddedLogos: Boolean) = JSONArray().apply {
        cards.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id)
                put("storeId", c.storeId)
                put("storeName", c.storeName)
                put("colorHex", c.colorHex)
                put("badge", c.badge)
                put("cardNumber", c.cardNumber)
                put("barcodeFormat", c.barcodeFormat)
                put("customName", c.customName)
                put("customLogoPath", c.customLogoPath)
                put("frontPhotoPath", c.frontPhotoPath)
                put("backPhotoPath", c.backPhotoPath)
                put("detailPhotoPath", c.detailPhotoPath)
                put("detailBackPhotoPath", c.detailBackPhotoPath)
                put("shoppingItems", JSONArray().apply { c.shoppingItems.forEach { put(it) } })
                if (includeEmbeddedLogos) {
                    embedFile(this, "customLogoData", c.customLogoPath)
                    embedFile(this, "frontPhotoData", c.frontPhotoPath)
                    embedFile(this, "backPhotoData", c.backPhotoPath)
                    embedFile(this, "detailPhotoData", c.detailPhotoPath)
                    embedFile(this, "detailBackPhotoData", c.detailBackPhotoPath)
                }
                put("favorite", c.favorite)
                put("createdAt", c.createdAt)
            })
        }
    }

    private fun parseCards(array: JSONArray, restoreEmbeddedLogos: Boolean): List<LoyaltyCard> = buildList {
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            var customLogoPath = o.optString("customLogoPath", "")
            var frontPhotoPath = o.optString("frontPhotoPath", "")
            var backPhotoPath = o.optString("backPhotoPath", "")
            var detailPhotoPath = o.optString("detailPhotoPath", "")
            var detailBackPhotoPath = o.optString("detailBackPhotoPath", "")
            if (restoreEmbeddedLogos) {
                customLogoPath = restoreFile(o, "customLogoData", customLogoPath, "custom_logos", "logo", ".img")
                frontPhotoPath = restoreFile(o, "frontPhotoData", frontPhotoPath, "card_photos", "front", ".jpg")
                backPhotoPath = restoreFile(o, "backPhotoData", backPhotoPath, "card_photos", "back", ".jpg")
                detailPhotoPath = restoreFile(o, "detailPhotoData", detailPhotoPath, "card_photos", "detail_front", ".jpg")
                detailBackPhotoPath = restoreFile(o, "detailBackPhotoData", detailBackPhotoPath, "card_photos", "detail_back", ".jpg")
            }
            add(
                LoyaltyCard(
                    id = o.getString("id"),
                    storeId = o.getString("storeId"),
                    storeName = o.getString("storeName"),
                    colorHex = o.getString("colorHex"),
                    badge = o.optString("badge", "K"),
                    cardNumber = o.getString("cardNumber"),
                    barcodeFormat = o.optString("barcodeFormat", "CODE_128"),
                    customName = o.optString("customName", ""),
                    customLogoPath = customLogoPath,
                    frontPhotoPath = frontPhotoPath,
                    backPhotoPath = backPhotoPath,
                    detailPhotoPath = detailPhotoPath,
                    detailBackPhotoPath = detailBackPhotoPath,
                    shoppingItems = buildList { val a = o.optJSONArray("shoppingItems"); if (a != null) for (j in 0 until a.length()) { val item = a.optString(j).trim(); if (item.isNotBlank()) add(item) } },
                    favorite = o.optBoolean("favorite", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
    }

    private fun embedFile(target: JSONObject, key: String, path: String) {
        if (path.isBlank()) return
        val file = File(path)
        if (!file.isFile) return
        runCatching { target.put(key, Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)) }
    }

    private fun restoreFile(o: JSONObject, dataKey: String, originalPath: String, dirName: String, prefix: String, suffix: String): String {
        val data = o.optString(dataKey, "")
        if (data.isNotBlank()) {
            return runCatching {
                val dir = File(appContext.filesDir, dirName).apply { mkdirs() }
                val target = File(dir, "${prefix}_${UUID.randomUUID()}$suffix")
                target.writeBytes(Base64.decode(data, Base64.DEFAULT))
                target.absolutePath
            }.getOrDefault("")
        }
        return if (originalPath.isNotBlank() && File(originalPath).isFile) originalPath else ""
    }

}
