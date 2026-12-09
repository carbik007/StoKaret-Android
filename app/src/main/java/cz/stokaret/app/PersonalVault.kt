package cz.stokaret.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.SecretKeySpec
import java.security.SecureRandom
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipInputStream
import java.util.zip.ZipEntry

/** Files and metadata are encrypted at rest; never exported in ordinary loyalty-card backups. */
internal class PersonalVault(private val context: Context) {
    private val directory = File(context.filesDir, "private_documents").apply { mkdirs() }
    private val alias = "stokaret_personal_v1"
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun encrypt(bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return cipher.iv + cipher.doFinal(bytes)
    }
    private fun decrypt(bytes: ByteArray): ByteArray {
        require(bytes.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size))
    }
    data class Document(val id: String, val type: String, val title: String, val note: String, val expiry: String, val front: Boolean, val back: Boolean, val tags: List<String> = emptyList(), val extraPhotos: Int = 0)
    fun load(): List<Document> = runCatching {
        val file = File(directory, "index.enc")
        if (!file.exists()) return emptyList()
        val arr = JSONArray(String(decrypt(file.readBytes()), Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Document(o.getString("id"), o.getString("type"), o.getString("title"), o.optString("note"), o.optString("expiry"), o.optBoolean("front"), o.optBoolean("back"), (o.optJSONArray("tags") ?: JSONArray()).let { tags -> (0 until tags.length()).map { j -> tags.optString(j) }.filter { it.isNotBlank() } }, o.optInt("extraPhotos", 0))
        }
    }.getOrDefault(emptyList())
    fun save(documents: List<Document>) {
        val arr = JSONArray()
        documents.forEach { d -> arr.put(JSONObject().put("id", d.id).put("type", d.type).put("title", d.title).put("note", d.note).put("expiry", d.expiry).put("front", d.front).put("back", d.back).put("tags", JSONArray(d.tags)).put("extraPhotos", d.extraPhotos)) }
        File(directory, "index.enc").writeBytes(encrypt(arr.toString().toByteArray()))
    }
    fun setPhoto(id: String, side: String, bytes: ByteArray) {
        require(side == "front" || side == "back" || Regex("extra_[0-9]{1,3}").matches(side))
        File(directory, "${id}_${side}.enc").writeBytes(encrypt(bytes))
    }
    fun photo(id: String, side: String): Bitmap? = runCatching {
        val bytes = decrypt(File(directory, "${id}_${side}.enc").readBytes())
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
    fun delete(id: String) {
        directory.listFiles()?.filter { it.name.startsWith("${id}_") && it.name.endsWith(".enc") }?.forEach { it.delete() }
    }
    private fun portableKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, 210_000, 256)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally { spec.clearPassword() }
    }
    fun exportProtected(password: CharArray): ByteArray {
        require(password.size >= 10) { "Heslo musí mít alespoň 10 znaků." }
        val payload = ByteArrayOutputStream()
        ZipOutputStream(payload).use { zip ->
            val index = File(directory, "index.enc")
            if (index.exists()) {
                val plain = decrypt(index.readBytes())
                zip.putNextEntry(ZipEntry("index.json")); zip.write(plain); zip.closeEntry(); plain.fill(0)
            }
            for (doc in load()) {
                val sides = listOf("front", "back") + (1..doc.extraPhotos).map { "extra_$it" }
                for (side in sides) {
                    val file = File(directory, "${doc.id}_${side}.enc")
                    if (!file.exists()) continue
                    val plain = decrypt(file.readBytes())
                    zip.putNextEntry(ZipEntry("photos/${doc.id}_${side}.jpg"))
                    zip.write(plain); zip.closeEntry(); plain.fill(0)
                }
            }
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, portableKey(password, salt))
        return "SKPV2".toByteArray(Charsets.US_ASCII) + salt + cipher.iv + cipher.doFinal(payload.toByteArray())
    }
    fun importProtected(archive: ByteArray, password: CharArray): List<Document> {
        require(archive.size > 50 && String(archive, 0, 5, Charsets.US_ASCII) == "SKPV2") { "Neplatný archiv." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, portableKey(password, archive.copyOfRange(5, 21)),
            GCMParameterSpec(128, archive.copyOfRange(21, 33)))
        val decrypted = cipher.doFinal(archive.copyOfRange(33, archive.size))
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(decrypted)).use { zip ->
            var item = zip.nextEntry
            while (item != null) {
                val name = item.name
                require(name == "index.json" || Regex("photos/[a-zA-Z0-9-]+_(front|back|extra_[0-9]{1,3})\\.jpg").matches(name)) {
                    "Neplatná položka archivu."
                }
                require(entries.size < 1000) { "Příliš mnoho souborů." }
                val bytes = zip.readBytes()
                require(bytes.size <= 25_000_000) { "Soubor je příliš velký." }
                entries[name] = bytes
                zip.closeEntry(); item = zip.nextEntry
            }
        }
        decrypted.fill(0)
        val array = JSONArray(String(entries["index.json"] ?: error("Chybí seznam dokladů."), Charsets.UTF_8))
        require(array.length() <= 300) { "Příliš mnoho dokladů." }
        val imported = (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val id = o.getString("id")
            require(Regex("[a-zA-Z0-9-]+").matches(id)) { "Neplatné ID." }
            val tags = o.optJSONArray("tags") ?: JSONArray()
            Document(id, o.optString("type"), o.optString("title"), o.optString("note"),
                o.optString("expiry"), o.optBoolean("front"), o.optBoolean("back"),
                (0 until tags.length()).map { tags.optString(it) }, o.optInt("extraPhotos", 0).coerceIn(0, 100))
        }
        val existing = load()
        val ids = existing.map { it.id }.toSet()
        val additions = imported.filterNot { it.id in ids }
        additions.forEach { doc ->
            (listOf("front", "back") + (1..doc.extraPhotos).map { "extra_$it" }).forEach { side ->
                entries["photos/${doc.id}_${side}.jpg"]?.let { setPhoto(doc.id, side, it) }
            }
        }
        val combined = existing + additions
        save(combined)
        entries.values.forEach { it.fill(0) }
        return combined
    }
}
