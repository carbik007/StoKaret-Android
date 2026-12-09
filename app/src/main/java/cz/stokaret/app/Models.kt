package cz.stokaret.app

data class StorePreset(
    val id: String,
    val name: String,
    val colorHex: String,
    val badge: String,
    val category: String,
    val logoRes: Int? = null
)

data class LoyaltyCard(
    val id: String,
    val storeId: String,
    val storeName: String,
    val colorHex: String,
    val badge: String,
    val cardNumber: String,
    val barcodeFormat: String,
    val customName: String = "",
    val customLogoPath: String = "",
    val frontPhotoPath: String = "",
    val backPhotoPath: String = "",
    val detailPhotoPath: String = "",
    val detailBackPhotoPath: String = "",
    val shoppingItems: List<String> = emptyList(),
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

sealed interface AppScreen {
    data object Home : AppScreen
    data object Stores : AppScreen
    data class Scanner(val store: StorePreset) : AppScreen
    data class Manual(val store: StorePreset) : AppScreen
    data class Detail(val cardId: String) : AppScreen
    data class Reorder(val cardId: String) : AppScreen
    data object Personal : AppScreen
    data object Backup : AppScreen
    data object Settings : AppScreen
}
