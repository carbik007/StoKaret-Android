package cz.stokaret.app

import android.content.Context

enum class AppLanguage(val code: String, val label: String, val flag: String) {
    CS("cs", "Čeština", "🇨🇿"),
    EN("en", "English", "🇬🇧"),
    SK("sk", "Slovenčina", "🇸🇰"),
    PL("pl", "Polski", "🇵🇱"),
    DE("de", "Deutsch", "🇩🇪"),
    FR("fr", "Français", "🇫🇷"),
    ES("es", "Español", "🇪🇸");

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: CS
    }
}


enum class AppAccent(val code: String, val labelCs: String, val hex: String) {
    PURPLE("purple", "Fialová", "#6D28D9"),
    BLUE("blue", "Modrá", "#1565C0"),
    GREEN("green", "Zelená", "#2E7D32"),
    RED("red", "Červená", "#C62828"),
    ORANGE("orange", "Oranžová", "#EF6C00"),
    TEAL("teal", "Tyrkysová", "#00897B");

    companion object {
        fun fromCode(code: String?): AppAccent = entries.firstOrNull { it.code == code } ?: PURPLE
    }
}


enum class AppThemeMode(val code: String, val labelCs: String) {
    SYSTEM("system", "Podle systému"),
    LIGHT("light", "Světlý"),
    DARK("dark", "Tmavý");

    companion object {
        fun fromCode(code: String?): AppThemeMode = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("stokaret_settings", Context.MODE_PRIVATE)
    fun language(): AppLanguage = AppLanguage.fromCode(prefs.getString("language", "cs"))
    fun setLanguage(language: AppLanguage) = prefs.edit().putString("language", language.code).apply()
    fun cardColumns(): Int = prefs.getInt("card_columns", 2).coerceIn(2, 3)
    fun setCardColumns(columns: Int) = prefs.edit().putInt("card_columns", columns.coerceIn(2, 3)).apply()
    fun accent(): AppAccent = AppAccent.fromCode(prefs.getString("accent", AppAccent.PURPLE.code))
    fun setAccent(accent: AppAccent) = prefs.edit().putString("accent", accent.code).apply()
    fun themeMode(): AppThemeMode = AppThemeMode.fromCode(prefs.getString("theme_mode", AppThemeMode.SYSTEM.code))
    fun setThemeMode(mode: AppThemeMode) = prefs.edit().putString("theme_mode", mode.code).apply()
    fun ownerName(): String = prefs.getString("owner_name", "") ?: ""
    fun setOwnerName(name: String) = prefs.edit().putString("owner_name", name.trim()).apply()
    fun maximizeCardBrightness(): Boolean = prefs.getBoolean("maximize_card_brightness", true)
    fun setMaximizeCardBrightness(enabled: Boolean) = prefs.edit().putBoolean("maximize_card_brightness", enabled).apply()
}

object Tr {
    private val en = mapOf(
        "Načíst EAN / QR z galerie" to "Read EAN / QR from gallery",
        "Načítám kód…" to "Reading code…",
        "Kód načten. Zkontrolujte číslo karty a typ kódu." to "Code read. Check the card number and code type.",
        "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód." to "No supported barcode or QR code was found in the image.",
        "Obrázek se nepodařilo přečíst." to "Could not read the image.",
        "Vyberte kód z obrázku" to "Select a code from the image",
        "Karty a zobrazení" to "Cards and display",
        "Motiv" to "Theme",
        "Zvýšit jas při zobrazení karty" to "Increase brightness when viewing a card",
        "Při otevření detailu karty nastaví displej na maximální jas." to "Sets the display to maximum brightness when a card detail is opened.",
        "Tato akce kartu trvale odstraní." to "This action permanently deletes the card.",
        "Přibližujte dvěma prsty a posouváním zobrazte malé údaje." to "Pinch with two fingers and pan to read small details.",
        "Klepnutím na náhled otevřete fotografii. Ve velkém náhledu ji lze přibližovat dvěma prsty." to "Tap a preview to open the photo. In the large view, pinch with two fingers to zoom.",
        "Vzhled" to "Appearance",
        "Podle systému" to "System default",
        "Světlý" to "Light",
        "Tmavý" to "Dark",
        "Vyberte světlý, tmavý nebo systémový vzhled." to "Choose light, dark, or system appearance.",
        "Barva aplikace" to "App color",
        "Fialová" to "Purple",
        "Modrá" to "Blue",
        "Zelená" to "Green",
        "Červená" to "Red",
        "Oranžová" to "Orange",
        "Tyrkysová" to "Teal",
        "Vyberte hlavní barvu aplikace." to "Choose the main app color.",
        "Rozložení karet" to "Card layout",
        "Počet sloupců" to "Number of columns",
        "Zvolte dva nebo tři sloupce v přehledu karet." to "Choose two or three columns in the card overview.",
        "Karty" to "Cards", "Přidat" to "Add", "Záloha" to "Backup", "Nastavení" to "Settings",
        "Hledat karty" to "Search cards", "Přidat kartu" to "Add card", "Hledat obchod" to "Search store",
        "Vše" to "All", "Změnit pozici" to "Change position", "Přidat do oblíbených" to "Add to favorites",
        "Odebrat z oblíbených" to "Remove from favorites", "Smazat kartu" to "Delete card",
        "Zadat ručně" to "Enter manually", "Galerie" to "Gallery", "Poznámka ke kartě" to "Card note",
        "Číslo karty" to "Card number", "Typ čárového kódu" to "Code type", "Uložit kartu" to "Save card",
        "Karta" to "Card", "Oblíbené" to "Favorite", "Uložit" to "Save", "Zrušit" to "Cancel", "Smazat" to "Delete",
        "Změnit pořadí" to "Change order", "Nahoru" to "Up", "Dolů" to "Down", "Jazyk" to "Language",
        "Záloha a obnova" to "Backup and restore", "Vytvořit zálohu" to "Create backup", "Uložit zálohu" to "Save backup",
        "Obnovit ze zálohy" to "Restore from backup", "Vybrat zálohu" to "Choose backup", "O aplikaci" to "About",
        "Naskenovat" to "Scan", "Jiný obchod" to "Other store", "Jiná karta" to "Other card", "Název obchodu" to "Store name",
        "Barva (#RRGGBB)" to "Color (#RRGGBB)", "Nahrát vlastní logo" to "Upload custom logo", "Změnit vlastní logo" to "Change custom logo", "Odebrat" to "Remove", "QR kód" to "QR code", "Čárový kód" to "Barcode", "Fotografie fyzické karty" to "Physical card photos", "Přední strana" to "Front side", "Zadní strana" to "Back side", "Vyfotit" to "Take photo", "Vyfotit znovu" to "Retake", "Fotografie karty" to "Card photos", "Podpořit přes PayPal" to "Support via PayPal", "Pokud je pro vás aplikace StoKaret užitečná a chcete ocenit čas věnovaný jejímu vývoji a dalšímu vylepšování, můžete autora dobrovolně podpořit prostřednictvím PayPal. Každá podpora pomáhá udržovat aplikaci a rozvíjet nové funkce. Děkuji." to "If StoKaret is useful to you and you would like to appreciate the time spent developing and improving it, you can voluntarily support the author via PayPal. Every contribution helps maintain the app and develop new features. Thank you."
    )
    private val sk = mapOf(
        "Načíst EAN / QR z galerie" to "Načítať EAN / QR z galérie",
        "Načítám kód…" to "Načítavam kód…",
        "Kód načten. Zkontrolujte číslo karty a typ kódu." to "Kód načítaný. Skontrolujte číslo karty a typ kódu.",
        "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód." to "Na obrázku sa nenašiel podporovaný čiarový alebo QR kód.",
        "Obrázek se nepodařilo přečíst." to "Obrázok sa nepodarilo prečítať.",
        "Vyberte kód z obrázku" to "Vyberte kód z obrázka",
        "Karty a zobrazení" to "Karty a zobrazenie",
        "Motiv" to "Motív",
        "Zvýšit jas při zobrazení karty" to "Zvýšiť jas pri zobrazení karty",
        "Při otevření detailu karty nastaví displej na maximální jas." to "Pri otvorení detailu karty nastaví displej na maximálny jas.",
        "Tato akce kartu trvale odstraní." to "Táto akcia kartu natrvalo odstráni.",
        "Přibližujte dvěma prsty a posouváním zobrazte malé údaje." to "Približujte dvoma prstami a posúvaním zobrazte malé údaje.",
        "Klepnutím na náhled otevřete fotografii. Ve velkém náhledu ji lze přibližovat dvěma prsty." to "Klepnutím na náhľad otvoríte fotografiu. Vo veľkom náhľade ju možno priblížiť dvoma prstami.",
        "Vzhled" to "Vzhľad",
        "Podle systému" to "Podľa systému",
        "Světlý" to "Svetlý",
        "Tmavý" to "Tmavý",
        "Vyberte světlý, tmavý nebo systémový vzhled." to "Vyberte svetlý, tmavý alebo systémový vzhľad.",
        "Barva aplikace" to "Farba aplikácie",
        "Fialová" to "Fialová",
        "Modrá" to "Modrá",
        "Zelená" to "Zelená",
        "Červená" to "Červená",
        "Oranžová" to "Oranžová",
        "Tyrkysová" to "Tyrkysová",
        "Vyberte hlavní barvu aplikace." to "Vyberte hlavnú farbu aplikácie.",
        "Rozložení karet" to "Rozloženie kariet",
        "Počet sloupců" to "Počet stĺpcov",
        "Zvolte dva nebo tři sloupce v přehledu karet." to "Zvoľte dva alebo tri stĺpce v prehľade kariet.",
        "Karty" to "Karty", "Přidat" to "Pridať", "Záloha" to "Záloha", "Nastavení" to "Nastavenia",
        "Hledat karty" to "Hľadať karty", "Přidat kartu" to "Pridať kartu", "Hledat obchod" to "Hľadať obchod",
        "Vše" to "Všetko", "Změnit pozici" to "Zmeniť pozíciu", "Přidat do oblíbených" to "Pridať medzi obľúbené",
        "Odebrat z oblíbených" to "Odobrať z obľúbených", "Smazat kartu" to "Vymazať kartu",
        "Zadat ručně" to "Zadať ručne", "Galerie" to "Galéria", "Poznámka ke kartě" to "Poznámka ku karte",
        "Číslo karty" to "Číslo karty", "Typ čárového kódu" to "Typ kódu", "Uložit kartu" to "Uložiť kartu",
        "Karta" to "Karta", "Oblíbené" to "Obľúbené", "Uložit" to "Uložiť", "Zrušit" to "Zrušiť", "Smazat" to "Vymazať",
        "Změnit pořadí" to "Zmeniť poradie", "Nahoru" to "Hore", "Dolů" to "Dole", "Jazyk" to "Jazyk",
        "Záloha a obnova" to "Záloha a obnova", "Vytvořit zálohu" to "Vytvoriť zálohu", "Uložit zálohu" to "Uložiť zálohu",
        "Obnovit ze zálohy" to "Obnoviť zo zálohy", "Vybrat zálohu" to "Vybrať zálohu", "O aplikaci" to "O aplikácii",
        "Naskenovat" to "Naskenovať", "Jiný obchod" to "Iný obchod", "Jiná karta" to "Iná karta", "Název obchodu" to "Názov obchodu",
        "Barva (#RRGGBB)" to "Farba (#RRGGBB)", "Nahrát vlastní logo" to "Nahrať vlastné logo", "Změnit vlastní logo" to "Zmeniť vlastné logo", "Odebrat" to "Odobrať", "QR kód" to "QR kód", "Čárový kód" to "Čiarový kód", "Fotografie fyzické karty" to "Fotografie fyzickej karty", "Přední strana" to "Predná strana", "Zadní strana" to "Zadná strana", "Vyfotit" to "Odfotiť", "Vyfotit znovu" to "Odfotiť znova", "Fotografie karty" to "Fotografie karty", "Podpořit přes PayPal" to "Podporiť cez PayPal", "Pokud je pro vás aplikace StoKaret užitečná a chcete ocenit čas věnovaný jejímu vývoji a dalšímu vylepšování, můžete autora dobrovolně podpořit prostřednictvím PayPal. Každá podpora pomáhá udržovat aplikaci a rozvíjet nové funkce. Děkuji." to "Ak je pre vás aplikácia StoKaret užitočná a chcete oceniť čas venovaný jej vývoju a ďalšiemu zlepšovaniu, môžete autora dobrovoľne podporiť cez PayPal. Každá podpora pomáha udržiavať aplikáciu a rozvíjať nové funkcie. Ďakujem."
    )
    private val pl = mapOf(
        "Načíst EAN / QR z galerie" to "Odczytaj EAN / QR z galerii",
        "Načítám kód…" to "Odczytywanie kodu…",
        "Kód načten. Zkontrolujte číslo karty a typ kódu." to "Kod odczytany. Sprawdź numer karty i typ kodu.",
        "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód." to "Nie znaleziono obsługiwanego kodu kreskowego ani QR na obrazie.",
        "Obrázek se nepodařilo přečíst." to "Nie udało się odczytać obrazu.",
        "Vyberte kód z obrázku" to "Wybierz kod z obrazu",
        "Karty a zobrazení" to "Karty i wyświetlanie",
        "Motiv" to "Motyw",
        "Zvýšit jas při zobrazení karty" to "Zwiększ jasność podczas wyświetlania karty",
        "Při otevření detailu karty nastaví displej na maximální jas." to "Po otwarciu szczegółów karty ustawia maksymalną jasność ekranu.",
        "Tato akce kartu trvale odstraní." to "Ta czynność trwale usunie kartę.",
        "Přibližujte dvěma prsty a posouváním zobrazte malé údaje." to "Powiększaj dwoma palcami i przesuwaj, aby odczytać drobne dane.",
        "Klepnutím na náhled otevřete fotografii. Ve velkém náhledu ji lze přibližovat dvěma prsty." to "Dotknij podglądu, aby otworzyć zdjęcie. W dużym widoku można powiększać je dwoma palcami.",
        "Vzhled" to "Wygląd",
        "Podle systému" to "Zgodnie z systemem",
        "Světlý" to "Jasny",
        "Tmavý" to "Ciemny",
        "Vyberte světlý, tmavý nebo systémový vzhled." to "Wybierz jasny, ciemny lub systemowy wygląd.",
        "Barva aplikace" to "Kolor aplikacji",
        "Fialová" to "Fioletowy",
        "Modrá" to "Niebieski",
        "Zelená" to "Zielony",
        "Červená" to "Czerwony",
        "Oranžová" to "Pomarańczowy",
        "Tyrkysová" to "Turkusowy",
        "Vyberte hlavní barvu aplikace." to "Wybierz główny kolor aplikacji.",
        "Rozložení karet" to "Układ kart",
        "Počet sloupců" to "Liczba kolumn",
        "Zvolte dva nebo tři sloupce v přehledu karet." to "Wybierz dwie lub trzy kolumny w widoku kart.",
        "Karty" to "Karty", "Přidat" to "Dodaj", "Záloha" to "Kopia", "Nastavení" to "Ustawienia",
        "Hledat karty" to "Szukaj kart", "Přidat kartu" to "Dodaj kartę", "Hledat obchod" to "Szukaj sklepu",
        "Vše" to "Wszystko", "Změnit pozici" to "Zmień pozycję", "Přidat do oblíbených" to "Dodaj do ulubionych",
        "Odebrat z oblíbených" to "Usuń z ulubionych", "Smazat kartu" to "Usuń kartę",
        "Zadat ručně" to "Wpisz ręcznie", "Galerie" to "Galeria", "Poznámka ke kartě" to "Notatka do karty",
        "Číslo karty" to "Numer karty", "Typ čárového kódu" to "Typ kodu", "Uložit kartu" to "Zapisz kartę",
        "Karta" to "Karta", "Oblíbené" to "Ulubione", "Uložit" to "Zapisz", "Zrušit" to "Anuluj", "Smazat" to "Usuń",
        "Změnit pořadí" to "Zmień kolejność", "Nahoru" to "W górę", "Dolů" to "W dół", "Jazyk" to "Język",
        "Záloha a obnova" to "Kopia i przywracanie", "Vytvořit zálohu" to "Utwórz kopię", "Uložit zálohu" to "Zapisz kopię",
        "Obnovit ze zálohy" to "Przywróć z kopii", "Vybrat zálohu" to "Wybierz kopię", "O aplikaci" to "O aplikacji",
        "Naskenovat" to "Skanuj", "Jiný obchod" to "Inny sklep", "Jiná karta" to "Inna karta", "Název obchodu" to "Nazwa sklepu",
        "Barva (#RRGGBB)" to "Kolor (#RRGGBB)", "Nahrát vlastní logo" to "Wgraj własne logo", "Změnit vlastní logo" to "Zmień własne logo", "Odebrat" to "Usuń", "QR kód" to "Kod QR", "Čárový kód" to "Kod kreskowy", "Fotografie fyzické karty" to "Zdjęcia fizycznej karty", "Přední strana" to "Przód", "Zadní strana" to "Tył", "Vyfotit" to "Zrób zdjęcie", "Vyfotit znovu" to "Zrób ponownie", "Fotografie karty" to "Zdjęcia karty", "Podpořit přes PayPal" to "Wesprzyj przez PayPal", "Pokud je pro vás aplikace StoKaret užitečná a chcete ocenit čas věnovaný jejímu vývoji a dalšímu vylepšování, můžete autora dobrovolně podpořit prostřednictvím PayPal. Každá podpora pomáhá udržovat aplikaci a rozvíjet nové funkce. Děkuji." to "Jeśli aplikacja StoKaret jest dla Ciebie przydatna i chcesz docenić czas poświęcony na jej rozwój i ulepszanie, możesz dobrowolnie wesprzeć autora przez PayPal. Każde wsparcie pomaga utrzymywać aplikację i rozwijać nowe funkcje. Dziękuję."
    )
    private val de = mapOf(
        "Načíst EAN / QR z galerie" to "EAN / QR aus Galerie lesen",
        "Načítám kód…" to "Code wird gelesen…",
        "Kód načten. Zkontrolujte číslo karty a typ kódu." to "Code gelesen. Prüfen Sie Kartennummer und Codetyp.",
        "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód." to "Kein unterstützter Strich- oder QR-Code im Bild gefunden.",
        "Obrázek se nepodařilo přečíst." to "Das Bild konnte nicht gelesen werden.",
        "Vyberte kód z obrázku" to "Code aus dem Bild auswählen",
        "Vzhled" to "Darstellung", "Podle systému" to "Systemstandard", "Světlý" to "Hell", "Tmavý" to "Dunkel",
        "Vyberte světlý, tmavý nebo systémový vzhled." to "Wählen Sie helles, dunkles oder systemabhängiges Design.",
        "Barva aplikace" to "App-Farbe", "Fialová" to "Violett", "Modrá" to "Blau", "Zelená" to "Grün", "Červená" to "Rot", "Oranžová" to "Orange", "Tyrkysová" to "Türkis",
        "Vyberte hlavní barvu aplikace." to "Wählen Sie die Hauptfarbe der App.", "Rozložení karet" to "Kartenlayout", "Počet sloupců" to "Anzahl der Spalten",
        "Zvolte dva nebo tři sloupce v přehledu karet." to "Wählen Sie zwei oder drei Spalten in der Kartenübersicht.",
        "Karty" to "Karten", "Přidat" to "Hinzufügen", "Záloha" to "Sicherung", "Nastavení" to "Einstellungen", "Hledat karty" to "Karten suchen",
        "Přidat kartu" to "Karte hinzufügen", "Hledat obchod" to "Geschäft suchen", "Vše" to "Alle", "Změnit pozici" to "Position ändern",
        "Přidat do oblíbených" to "Zu Favoriten hinzufügen", "Odebrat z oblíbených" to "Aus Favoriten entfernen", "Smazat kartu" to "Karte löschen",
        "Zadat ručně" to "Manuell eingeben", "Galerie" to "Galerie", "Poznámka ke kartě" to "Kartennotiz", "Číslo karty" to "Kartennummer",
        "Typ čárového kódu" to "Codetyp", "Uložit kartu" to "Karte speichern", "Karta" to "Karte", "Oblíbené" to "Favorit", "Uložit" to "Speichern",
        "Zrušit" to "Abbrechen", "Smazat" to "Löschen", "Změnit pořadí" to "Reihenfolge ändern", "Nahoru" to "Nach oben", "Dolů" to "Nach unten",
        "Jazyk" to "Sprache", "Záloha a obnova" to "Sicherung und Wiederherstellung", "Vytvořit zálohu" to "Sicherung erstellen", "Uložit zálohu" to "Sicherung speichern",
        "Obnovit ze zálohy" to "Aus Sicherung wiederherstellen", "Vybrat zálohu" to "Sicherung auswählen", "O aplikaci" to "Über die App", "Naskenovat" to "Scannen",
        "Jiný obchod" to "Anderes Geschäft", "Jiná karta" to "Andere Karte", "Název obchodu" to "Geschäftsname", "Název karty" to "Kartenname",
        "Barva (#RRGGBB)" to "Farbe (#RRGGBB)", "Nahrát vlastní logo" to "Eigenes Logo hochladen", "Změnit vlastní logo" to "Eigenes Logo ändern", "Odebrat" to "Entfernen",
        "QR kód" to "QR-Code", "Čárový kód" to "Strichcode", "Fotografie fyzické karty" to "Fotos der physischen Karte", "Přední strana" to "Vorderseite",
        "Zadní strana" to "Rückseite", "Vyfotit" to "Fotografieren", "Vyfotit znovu" to "Erneut fotografieren", "Fotografie karty" to "Kartenfotos",
        "Otočit o 90°" to "Um 90° drehen", "Oříznout fotografii karty" to "Kartenfoto zuschneiden", "Velikost výřezu" to "Ausschnittgröße", "Použít ořez" to "Ausschnitt übernehmen",
        "Posuňte obdélník na okraje karty. Sevřením nebo rozevřením prstů měníte jeho velikost; poměr stran karty zůstává zachovaný." to "Verschieben Sie das Rechteck an die Kartenränder. Mit zwei Fingern ändern Sie seine Größe; das Seitenverhältnis bleibt erhalten.",
        "Zpětná vazba" to "Feedback", "Napsat e-mail" to "E-Mail schreiben", "Podpořit přes PayPal" to "Über PayPal unterstützen", "Pokud je pro vás aplikace StoKaret užitečná a chcete ocenit čas věnovaný jejímu vývoji a dalšímu vylepšování, můžete autora dobrovolně podpořit prostřednictvím PayPal. Každá podpora pomáhá udržovat aplikaci a rozvíjet nové funkce. Děkuji." to "Wenn StoKaret für Sie nützlich ist und Sie die Zeit würdigen möchten, die in die Entwicklung und Verbesserung der App investiert wird, können Sie den Autor freiwillig über PayPal unterstützen. Jede Unterstützung hilft, die App zu pflegen und neue Funktionen zu entwickeln. Vielen Dank.", "Název karty" to "Kartenname", "Otočit o 90°" to "Um 90° drehen", "Oříznout fotografii karty" to "Kartenfoto zuschneiden", "Použít ořez" to "Zuschnitt anwenden", "Velikost výřezu" to "Ausschnittgröße", "Posuňte obdélník na okraje karty. Sevřením nebo rozevřením prstů měníte jeho velikost; poměr stran karty zůstává zachovaný." to "Verschieben Sie den Rahmen an die Kartenränder. Mit einer Zwei-Finger-Geste ändern Sie seine Größe; das Seitenverhältnis bleibt erhalten.", "Máte nápad, co by aplikace StoKaret měla umět? Chybí vám některá funkce nebo chcete přidat další obchod či věrnostní kartu mezi připravené šablony? Kontaktujte nás. Vaše náměty pomohou aplikaci dále vylepšovat a rozšiřovat." to "Haben Sie eine Idee für StoKaret? Fehlt eine Funktion oder möchten Sie ein weiteres Geschäft bzw. eine Kundenkarte als Vorlage hinzufügen? Kontaktieren Sie uns. Ihr Feedback hilft uns, die App weiterzuentwickeln.",
        "Máte nápad, co by aplikace StoKaret měla umět? Chybí vám některá funkce nebo chcete přidat další obchod či věrnostní kartu mezi připravené šablony? Kontaktujte nás. Vaše náměty pomohou aplikaci dále vylepšovat a rozšiřovat." to "Haben Sie eine Idee für StoKaret? Fehlt eine Funktion oder möchten Sie ein weiteres Geschäft bzw. eine Kundenkarte als Vorlage hinzufügen? Kontaktieren Sie uns. Ihr Feedback hilft uns, die App weiterzuentwickeln."
    )
    private val fr = mapOf(
        "Načíst EAN / QR z galerie" to "Lire EAN / QR depuis la galerie",
        "Načítám kód…" to "Lecture du code…",
        "Kód načten. Zkontrolujte číslo karty a typ kódu." to "Code lu. Vérifiez le numéro de carte et le type de code.",
        "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód." to "Aucun code-barres ou QR compatible trouvé dans l’image.",
        "Obrázek se nepodařilo přečíst." to "Impossible de lire l’image.",
        "Vyberte kód z obrázku" to "Choisissez un code dans l’image",
        "Vzhled" to "Apparence", "Podle systému" to "Selon le système", "Světlý" to "Clair", "Tmavý" to "Sombre",
        "Vyberte světlý, tmavý nebo systémový vzhled." to "Choisissez le thème clair, sombre ou celui du système.", "Barva aplikace" to "Couleur de l’application",
        "Fialová" to "Violet", "Modrá" to "Bleu", "Zelená" to "Vert", "Červená" to "Rouge", "Oranžová" to "Orange", "Tyrkysová" to "Turquoise",
        "Vyberte hlavní barvu aplikace." to "Choisissez la couleur principale de l’application.", "Rozložení karet" to "Disposition des cartes", "Počet sloupců" to "Nombre de colonnes",
        "Zvolte dva nebo tři sloupce v přehledu karet." to "Choisissez deux ou trois colonnes dans l’aperçu des cartes.", "Karty" to "Cartes", "Přidat" to "Ajouter",
        "Záloha" to "Sauvegarde", "Nastavení" to "Paramètres", "Hledat karty" to "Rechercher des cartes", "Přidat kartu" to "Ajouter une carte", "Hledat obchod" to "Rechercher un magasin",
        "Vše" to "Tout", "Změnit pozici" to "Changer la position", "Přidat do oblíbených" to "Ajouter aux favoris", "Odebrat z oblíbených" to "Retirer des favoris",
        "Smazat kartu" to "Supprimer la carte", "Zadat ručně" to "Saisir manuellement", "Galerie" to "Galerie", "Poznámka ke kartě" to "Note de la carte",
        "Číslo karty" to "Numéro de carte", "Typ čárového kódu" to "Type de code", "Uložit kartu" to "Enregistrer la carte", "Karta" to "Carte", "Oblíbené" to "Favori",
        "Uložit" to "Enregistrer", "Zrušit" to "Annuler", "Smazat" to "Supprimer", "Změnit pořadí" to "Modifier l’ordre", "Nahoru" to "Monter", "Dolů" to "Descendre",
        "Jazyk" to "Langue", "Záloha a obnova" to "Sauvegarde et restauration", "Vytvořit zálohu" to "Créer une sauvegarde", "Uložit zálohu" to "Enregistrer la sauvegarde",
        "Obnovit ze zálohy" to "Restaurer une sauvegarde", "Vybrat zálohu" to "Choisir une sauvegarde", "O aplikaci" to "À propos", "Naskenovat" to "Scanner",
        "Jiný obchod" to "Autre magasin", "Jiná karta" to "Autre carte", "Název obchodu" to "Nom du magasin", "Název karty" to "Nom de la carte",
        "Barva (#RRGGBB)" to "Couleur (#RRGGBB)", "Nahrát vlastní logo" to "Importer un logo personnalisé", "Změnit vlastní logo" to "Modifier le logo personnalisé", "Odebrat" to "Retirer",
        "QR kód" to "Code QR", "Čárový kód" to "Code-barres", "Fotografie fyzické karty" to "Photos de la carte physique", "Přední strana" to "Recto", "Zadní strana" to "Verso",
        "Vyfotit" to "Photographier", "Vyfotit znovu" to "Reprendre la photo", "Fotografie karty" to "Photos de la carte", "Otočit o 90°" to "Tourner de 90°",
        "Oříznout fotografii karty" to "Recadrer la photo de la carte", "Velikost výřezu" to "Taille du recadrage", "Použít ořez" to "Appliquer le recadrage",
        "Posuňte obdélník na okraje karty. Sevřením nebo rozevřením prstů měníte jeho velikost; poměr stran karty zůstává zachovaný." to "Placez le rectangle sur les bords de la carte. Pincez pour modifier sa taille ; les proportions de la carte restent fixes.",
        "Zpětná vazba" to "Commentaires", "Napsat e-mail" to "Écrire un e-mail", "Podpořit přes PayPal" to "Soutenir via PayPal", "Pokud je pro vás aplikace StoKaret užitečná a chcete ocenit čas věnovaný jejímu vývoji a dalšímu vylepšování, můžete autora dobrovolně podpořit prostřednictvím PayPal. Každá podpora pomáhá udržovat aplikaci a rozvíjet nové funkce. Děkuji." to "Si StoKaret vous est utile et que vous souhaitez remercier l’auteur pour le temps consacré à son développement et à son amélioration, vous pouvez le soutenir volontairement via PayPal. Chaque contribution aide à maintenir l’application et à développer de nouvelles fonctions. Merci.", "Název karty" to "Nom de la carte", "Otočit o 90°" to "Tourner de 90°", "Oříznout fotografii karty" to "Recadrer la photo de la carte", "Použít ořez" to "Appliquer le recadrage", "Velikost výřezu" to "Taille du cadre", "Posuňte obdélník na okraje karty. Sevřením nebo rozevřením prstů měníte jeho velikost; poměr stran karty zůstává zachovaný." to "Déplacez le rectangle sur les bords de la carte. Pincez ou écartez les doigts pour modifier sa taille ; les proportions restent fixes.", "Máte nápad, co by aplikace StoKaret měla umět? Chybí vám některá funkce nebo chcete přidat další obchod či věrnostní kartu mezi připravené šablony? Kontaktujte nás. Vaše náměty pomohou aplikaci dále vylepšovat a rozšiřovat." to "Vous avez une idée pour StoKaret ? Une fonction vous manque ou vous souhaitez ajouter un magasin ou une carte de fidélité aux modèles ? Contactez-nous. Vos suggestions nous aident à améliorer l’application.",
        "Máte nápad, co by aplikace StoKaret měla umět? Chybí vám některá funkce nebo chcete přidat další obchod či věrnostní kartu mezi připravené šablony? Kontaktujte nás. Vaše náměty pomohou aplikaci dále vylepšovat a rozšiřovat." to "Vous avez une idée pour StoKaret ? Une fonction manque ou vous souhaitez ajouter un magasin ou une carte de fidélité aux modèles ? Contactez-nous. Vos suggestions nous aident à améliorer l’application."
    )
    private val es = mapOf(
        "Načíst EAN / QR z galerie" to "Leer EAN / QR de la galería",
        "Načítám kód…" to "Leyendo código…",
        "Kód načten. Zkontrolujte číslo karty a typ kódu." to "Código leído. Comprueba el número de tarjeta y el tipo de código.",
        "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód." to "No se encontró ningún código de barras o QR compatible en la imagen.",
        "Obrázek se nepodařilo přečíst." to "No se pudo leer la imagen.",
        "Vyberte kód z obrázku" to "Selecciona un código de la imagen",
        "Vzhled" to "Apariencia", "Podle systému" to "Según el sistema", "Světlý" to "Claro", "Tmavý" to "Oscuro",
        "Vyberte světlý, tmavý nebo systémový vzhled." to "Elige el tema claro, oscuro o el del sistema.", "Barva aplikace" to "Color de la aplicación",
        "Fialová" to "Morado", "Modrá" to "Azul", "Zelená" to "Verde", "Červená" to "Rojo", "Oranžová" to "Naranja", "Tyrkysová" to "Turquesa",
        "Vyberte hlavní barvu aplikace." to "Elige el color principal de la aplicación.", "Rozložení karet" to "Diseño de tarjetas", "Počet sloupců" to "Número de columnas",
        "Zvolte dva nebo tři sloupce v přehledu karet." to "Elige dos o tres columnas en la vista de tarjetas.", "Karty" to "Tarjetas", "Přidat" to "Añadir",
        "Záloha" to "Copia", "Nastavení" to "Ajustes", "Hledat karty" to "Buscar tarjetas", "Přidat kartu" to "Añadir tarjeta", "Hledat obchod" to "Buscar tienda",
        "Vše" to "Todo", "Změnit pozici" to "Cambiar posición", "Přidat do oblíbených" to "Añadir a favoritos", "Odebrat z oblíbených" to "Quitar de favoritos",
        "Smazat kartu" to "Eliminar tarjeta", "Zadat ručně" to "Introducir manualmente", "Galerie" to "Galería", "Poznámka ke kartě" to "Nota de la tarjeta",
        "Číslo karty" to "Número de tarjeta", "Typ čárového kódu" to "Tipo de código", "Uložit kartu" to "Guardar tarjeta", "Karta" to "Tarjeta", "Oblíbené" to "Favorita",
        "Uložit" to "Guardar", "Zrušit" to "Cancelar", "Smazat" to "Eliminar", "Změnit pořadí" to "Cambiar orden", "Nahoru" to "Subir", "Dolů" to "Bajar",
        "Jazyk" to "Idioma", "Záloha a obnova" to "Copia y restauración", "Vytvořit zálohu" to "Crear copia", "Uložit zálohu" to "Guardar copia",
        "Obnovit ze zálohy" to "Restaurar copia", "Vybrat zálohu" to "Elegir copia", "O aplikaci" to "Acerca de", "Naskenovat" to "Escanear",
        "Jiný obchod" to "Otra tienda", "Jiná karta" to "Otra tarjeta", "Název obchodu" to "Nombre de la tienda", "Název karty" to "Nombre de la tarjeta",
        "Barva (#RRGGBB)" to "Color (#RRGGBB)", "Nahrát vlastní logo" to "Subir logo propio", "Změnit vlastní logo" to "Cambiar logo propio", "Odebrat" to "Quitar",
        "QR kód" to "Código QR", "Čárový kód" to "Código de barras", "Fotografie fyzické karty" to "Fotos de la tarjeta física", "Přední strana" to "Anverso", "Zadní strana" to "Reverso",
        "Vyfotit" to "Fotografiar", "Vyfotit znovu" to "Volver a fotografiar", "Fotografie karty" to "Fotos de la tarjeta", "Otočit o 90°" to "Girar 90°",
        "Oříznout fotografii karty" to "Recortar foto de la tarjeta", "Velikost výřezu" to "Tamaño del recorte", "Použít ořez" to "Aplicar recorte",
        "Posuňte obdélník na okraje karty. Sevřením nebo rozevřením prstů měníte jeho velikost; poměr stran karty zůstává zachovaný." to "Mueve el rectángulo hasta los bordes de la tarjeta. Pellizca para cambiar su tamaño; la proporción de la tarjeta se mantiene fija.",
        "Zpětná vazba" to "Comentarios", "Napsat e-mail" to "Escribir correo", "Podpořit přes PayPal" to "Apoyar mediante PayPal", "Pokud je pro vás aplikace StoKaret užitečná a chcete ocenit čas věnovaný jejímu vývoji a dalšímu vylepšování, můžete autora dobrovolně podpořit prostřednictvím PayPal. Každá podpora pomáhá udržovat aplikaci a rozvíjet nové funkce. Děkuji." to "Si StoKaret te resulta útil y quieres agradecer el tiempo dedicado a su desarrollo y mejora, puedes apoyar voluntariamente al autor mediante PayPal. Cada contribución ayuda a mantener la aplicación y desarrollar nuevas funciones. Gracias.", "Název karty" to "Nombre de la tarjeta", "Otočit o 90°" to "Girar 90°", "Oříznout fotografii karty" to "Recortar foto de la tarjeta", "Použít ořez" to "Aplicar recorte", "Velikost výřezu" to "Tamaño del recorte", "Posuňte obdélník na okraje karty. Sevřením nebo rozevřením prstů měníte jeho velikost; poměr stran karty zůstává zachovaný." to "Mueve el rectángulo hasta los bordes de la tarjeta. Pellizca o separa los dedos para cambiar su tamaño; la proporción se mantiene fija.", "Máte nápad, co by aplikace StoKaret měla umět? Chybí vám některá funkce nebo chcete přidat další obchod či věrnostní kartu mezi připravené šablony? Kontaktujte nás. Vaše náměty pomohou aplikaci dále vylepšovat a rozšiřovat." to "¿Tienes una idea para StoKaret? ¿Falta alguna función o quieres añadir otra tienda o tarjeta de fidelidad a las plantillas? Contáctanos. Tus sugerencias ayudan a mejorar y ampliar la aplicación.",
        "Máte nápad, co by aplikace StoKaret měla umět? Chybí vám některá funkce nebo chcete přidat další obchod či věrnostní kartu mezi připravené šablony? Kontaktujte nás. Vaše náměty pomohou aplikaci dále vylepšovat a rozšiřovat." to "¿Tienes una idea para StoKaret? ¿Falta alguna función o quieres añadir otra tienda o tarjeta de fidelidad a las plantillas? Contáctanos. Tus sugerencias nos ayudan a seguir mejorando la aplicación."
    )

    private val share = mapOf(
        AppLanguage.EN to mapOf(
            "Sdílení" to "Sharing", "Jméno vlastníka karet" to "Card owner name", "Jméno, které se zobrazí na sdíleném obrázku karty." to "Name shown on the shared card image.",
            "Sdílet" to "Share", "Sdílet kartu" to "Share card", "Pro uživatele StoKaret" to "For StoKaret users", "Sdílet jako obrázek" to "Share as image",
            "Příjemce se StoKaret může kartu přímo importovat. Pro ostatní můžete vytvořit obrázek s logem, kódem a jménem vlastníka." to "A recipient with StoKaret can import the card directly. For everyone else, create an image with the logo, code and owner name.",
            "Vlastník" to "Owner", "Přidat sdílenou kartu?" to "Add shared card?", "Přidat kartu" to "Add card", "Sdílená karta byla přidána." to "Shared card added.", "Upravit kartu" to "Edit card", "Uložit změny" to "Save changes", "Zavřít" to "Close",
            "Nákupní seznam" to "Shopping list", "Přidat položku" to "Add item", "Nákupní seznam je prázdný." to "The shopping list is empty.", "Koupeno" to "Bought", "Poznamenejte si, co chcete koupit při příští návštěvě tohoto obchodu." to "Make a note of what you want to buy the next time you visit this store."
        ),
        AppLanguage.SK to mapOf(
            "Sdílení" to "Zdieľanie", "Jméno vlastníka karet" to "Meno vlastníka kariet", "Jméno, které se zobrazí na sdíleném obrázku karty." to "Meno, ktoré sa zobrazí na zdieľanom obrázku karty.",
            "Sdílet" to "Zdieľať", "Sdílet kartu" to "Zdieľať kartu", "Pro uživatele StoKaret" to "Pre používateľov StoKaret", "Sdílet jako obrázek" to "Zdieľať ako obrázok",
            "Příjemce se StoKaret může kartu přímo importovat. Pro ostatní můžete vytvořit obrázek s logem, kódem a jménem vlastníka." to "Príjemca so StoKaret môže kartu priamo importovať. Pre ostatných môžete vytvoriť obrázok s logom, kódom a menom vlastníka.",
            "Vlastník" to "Vlastník", "Přidat sdílenou kartu?" to "Pridať zdieľanú kartu?", "Přidat kartu" to "Pridať kartu", "Sdílená karta byla přidána." to "Zdieľaná karta bola pridaná.", "Upravit kartu" to "Upraviť kartu", "Uložit změny" to "Uložiť zmeny", "Zavřít" to "Zavrieť",
            "Nákupní seznam" to "Nákupný zoznam", "Přidat položku" to "Pridať položku", "Nákupní seznam je prázdný." to "Nákupný zoznam je prázdny.", "Koupeno" to "Kúpené", "Poznamenejte si, co chcete koupit při příští návštěvě tohoto obchodu." to "Poznačte si, čo chcete kúpiť pri najbližšej návšteve tohto obchodu."
        ),
        AppLanguage.PL to mapOf(
            "Sdílení" to "Udostępnianie", "Jméno vlastníka karet" to "Imię właściciela kart", "Jméno, které se zobrazí na sdíleném obrázku karty." to "Imię wyświetlane na udostępnionym obrazie karty.",
            "Sdílet" to "Udostępnij", "Sdílet kartu" to "Udostępnij kartę", "Pro uživatele StoKaret" to "Dla użytkowników StoKaret", "Sdílet jako obrázek" to "Udostępnij jako obraz",
            "Příjemce se StoKaret může kartu přímo importovat. Pro ostatní můžete vytvořit obrázek s logem, kódem a jménem vlastníka." to "Odbiorca ze StoKaret może bezpośrednio zaimportować kartę. Dla innych możesz utworzyć obraz z logo, kodem i imieniem właściciela.",
            "Vlastník" to "Właściciel", "Přidat sdílenou kartu?" to "Dodać udostępnioną kartę?", "Přidat kartu" to "Dodaj kartę", "Sdílená karta byla přidána." to "Udostępniona karta została dodana.", "Upravit kartu" to "Edytuj kartę", "Uložit změny" to "Zapisz zmiany", "Zavřít" to "Zamknij",
            "Nákupní seznam" to "Lista zakupów", "Přidat položku" to "Dodaj pozycję", "Nákupní seznam je prázdný." to "Lista zakupów jest pusta.", "Koupeno" to "Kupione", "Poznamenejte si, co chcete koupit při příští návštěvě tohoto obchodu." to "Zapisz, co chcesz kupić podczas następnej wizyty w tym sklepie."
        ),
        AppLanguage.DE to mapOf(
            "Karty a zobrazení" to "Karten und Anzeige",
            "Motiv" to "Design",
            "Zvýšit jas při zobrazení karty" to "Helligkeit beim Anzeigen einer Karte erhöhen",
            "Při otevření detailu karty nastaví displej na maximální jas." to "Beim Öffnen einer Karte wird die Displayhelligkeit auf Maximum gesetzt.",
            "Tato akce kartu trvale odstraní." to "Diese Aktion löscht die Karte dauerhaft.",
            "Přibližujte dvěma prsty a posouváním zobrazte malé údaje." to "Mit zwei Fingern zoomen und verschieben, um kleine Angaben zu lesen.",
            "Klepnutím na náhled otevřete fotografii. Ve velkém náhledu ji lze přibližovat dvěma prsty." to "Tippen Sie auf die Vorschau, um das Foto zu öffnen. In der Großansicht können Sie mit zwei Fingern zoomen.",
            "Sdílení" to "Teilen", "Jméno vlastníka karet" to "Name des Karteninhabers", "Jméno, které se zobrazí na sdíleném obrázku karty." to "Name, der auf dem geteilten Kartenbild angezeigt wird.",
            "Sdílet" to "Teilen", "Sdílet kartu" to "Karte teilen", "Pro uživatele StoKaret" to "Für StoKaret-Nutzer", "Sdílet jako obrázek" to "Als Bild teilen",
            "Příjemce se StoKaret může kartu přímo importovat. Pro ostatní můžete vytvořit obrázek s logem, kódem a jménem vlastníka." to "Empfänger mit StoKaret können die Karte direkt importieren. Für andere können Sie ein Bild mit Logo, Code und Inhabername erstellen.",
            "Vlastník" to "Inhaber", "Přidat sdílenou kartu?" to "Geteilte Karte hinzufügen?", "Přidat kartu" to "Karte hinzufügen", "Sdílená karta byla přidána." to "Geteilte Karte wurde hinzugefügt.", "Upravit kartu" to "Karte bearbeiten", "Uložit změny" to "Änderungen speichern", "Zavřít" to "Schließen",
            "Nákupní seznam" to "Einkaufsliste", "Přidat položku" to "Artikel hinzufügen", "Nákupní seznam je prázdný." to "Die Einkaufsliste ist leer.", "Koupeno" to "Gekauft", "Poznamenejte si, co chcete koupit při příští návštěvě tohoto obchodu." to "Notieren Sie, was Sie beim nächsten Besuch in diesem Geschäft kaufen möchten."
        ),
        AppLanguage.FR to mapOf(
            "Karty a zobrazení" to "Cartes et affichage",
            "Motiv" to "Thème",
            "Zvýšit jas při zobrazení karty" to "Augmenter la luminosité lors de l’affichage d’une carte",
            "Při otevření detailu karty nastaví displej na maximální jas." to "Règle l’écran sur la luminosité maximale lors de l’ouverture d’une carte.",
            "Tato akce kartu trvale odstraní." to "Cette action supprime définitivement la carte.",
            "Přibližujte dvěma prsty a posouváním zobrazte malé údaje." to "Pincez avec deux doigts et déplacez l’image pour lire les petits détails.",
            "Klepnutím na náhled otevřete fotografii. Ve velkém náhledu ji lze přibližovat dvěma prsty." to "Touchez l’aperçu pour ouvrir la photo. Dans la grande vue, pincez avec deux doigts pour zoomer.",
            "Sdílení" to "Partage", "Jméno vlastníka karet" to "Nom du titulaire des cartes", "Jméno, které se zobrazí na sdíleném obrázku karty." to "Nom affiché sur l’image partagée de la carte.",
            "Sdílet" to "Partager", "Sdílet kartu" to "Partager la carte", "Pro uživatele StoKaret" to "Pour les utilisateurs de StoKaret", "Sdílet jako obrázek" to "Partager comme image",
            "Příjemce se StoKaret může kartu přímo importovat. Pro ostatní můžete vytvořit obrázek s logem, kódem a jménem vlastníka." to "Un destinataire avec StoKaret peut importer directement la carte. Pour les autres, créez une image avec le logo, le code et le nom du titulaire.",
            "Vlastník" to "Titulaire", "Přidat sdílenou kartu?" to "Ajouter la carte partagée ?", "Přidat kartu" to "Ajouter la carte", "Sdílená karta byla přidána." to "La carte partagée a été ajoutée.", "Upravit kartu" to "Modifier la carte", "Uložit změny" to "Enregistrer les modifications", "Zavřít" to "Fermer",
            "Nákupní seznam" to "Liste de courses", "Přidat položku" to "Ajouter un article", "Nákupní seznam je prázdný." to "La liste de courses est vide.", "Koupeno" to "Acheté", "Poznamenejte si, co chcete koupit při příští návštěvě tohoto obchodu." to "Notez ce que vous souhaitez acheter lors de votre prochaine visite dans ce magasin."
        ),
        AppLanguage.ES to mapOf(
            "Karty a zobrazení" to "Tarjetas y visualización",
            "Motiv" to "Tema",
            "Zvýšit jas při zobrazení karty" to "Aumentar el brillo al mostrar una tarjeta",
            "Při otevření detailu karty nastaví displej na maximální jas." to "Al abrir una tarjeta, ajusta la pantalla al brillo máximo.",
            "Tato akce kartu trvale odstraní." to "Esta acción eliminará la tarjeta de forma permanente.",
            "Přibližujte dvěma prsty a posouváním zobrazte malé údaje." to "Amplía con dos dedos y desplaza la imagen para leer los datos pequeños.",
            "Klepnutím na náhled otevřete fotografii. Ve velkém náhledu ji lze přibližovat dvěma prsty." to "Toca la vista previa para abrir la foto. En la vista grande puedes ampliar con dos dedos.",
            "Sdílení" to "Compartir", "Jméno vlastníka karet" to "Nombre del titular de las tarjetas", "Jméno, které se zobrazí na sdíleném obrázku karty." to "Nombre que aparecerá en la imagen compartida de la tarjeta.",
            "Sdílet" to "Compartir", "Sdílet kartu" to "Compartir tarjeta", "Pro uživatele StoKaret" to "Para usuarios de StoKaret", "Sdílet jako obrázek" to "Compartir como imagen",
            "Příjemce se StoKaret může kartu přímo importovat. Pro ostatní můžete vytvořit obrázek s logem, kódem a jménem vlastníka." to "Un destinatario con StoKaret puede importar la tarjeta directamente. Para los demás, crea una imagen con el logotipo, el código y el nombre del titular.",
            "Vlastník" to "Titular", "Přidat sdílenou kartu?" to "¿Añadir tarjeta compartida?", "Přidat kartu" to "Añadir tarjeta", "Sdílená karta byla přidána." to "La tarjeta compartida se ha añadido.", "Upravit kartu" to "Editar tarjeta", "Uložit změny" to "Guardar cambios", "Zavřít" to "Cerrar",
            "Nákupní seznam" to "Lista de compras", "Přidat položku" to "Añadir artículo", "Nákupní seznam je prázdný." to "La lista de compras está vacía.", "Koupeno" to "Comprado", "Poznamenejte si, co chcete koupit při příští návštěvě tohoto obchodu." to "Anota lo que quieres comprar la próxima vez que visites esta tienda."
        )
    )

    fun t(lang: AppLanguage, cs: String): String {
        if (lang != AppLanguage.CS) share[lang]?.get(cs)?.let { return it }
        return when (lang) {
            AppLanguage.CS -> cs
            AppLanguage.EN -> en[cs] ?: cs
            AppLanguage.SK -> sk[cs] ?: cs
            AppLanguage.PL -> pl[cs] ?: cs
            AppLanguage.DE -> de[cs] ?: cs
            AppLanguage.FR -> fr[cs] ?: cs
            AppLanguage.ES -> es[cs] ?: cs
        }
    }
}
