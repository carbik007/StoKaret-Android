# StoKaret 1.6.29 – implementace

## 1. Platnost dokladů
- Dlouhé podržení dokladu → Datum platnosti, kalendář nebo ruční ISO datum YYYY-MM-DD.
- Datum se ukládá šifrovaně v PersonalVault; zobrazuje se na náhledu a v detailu.
- WorkManager denně kontroluje doklady s expirací během 30 dní, vytváří obecné upozornění bez osobních údajů.
- Android 13+ vyžaduje povolení oznámení; výzva je dostupná v dialogu platnosti.
- Upozornění se opakuje nejvýše jednou denně; systém může přesný čas posunout.

## 2. Šifrovaná přenositelná záloha
- Osobní → Záloha dokladů / Obnovit; Android Storage Access Framework pro výběr souboru.
- Heslo min. 10 znaků, PBKDF2-HMAC-SHA256 210 000 iterací, náhodná sůl, AES-256-GCM.
- Archiv .skpv obsahuje index, přední/zadní a další fotografie. Android Keystore klíč není exportován.
- Obnova je aditivní: shodné ID stávajícího dokladu se nepřepisuje.
- Heslo nelze obnovit. Záloha běžných karet je oddělená.

## 3. OCR
- V dlouhém podržení dokladu → Rozpoznat text (OCR).
- On-device ML Kit Latin text recognizer; rozpoznaný text je editovatelný a ukládá se pouze po potvrzení jako šifrovaná poznámka.
- Základní podpora latinky, bez garantované správnosti čísel, dat a identifikátorů. Nepoužívat bez kontroly.

## 4. Více fotografií
- V detailu dokladu tlačítka pro přidání dalších fotografií (extra_1, extra_2 ...).
- Další fotografie se ukládají šifrovaně, používají stejné ořezávání jako původní dvě strany.
- V celoobrazovkovém prohlížeči přepínání tažením přes všechny dostupné stránky; tlačítka Přední/Zadní zůstávají.
- Hromadný JPG export i šifrovaná záloha obsahují další fotografie.

## Zachování
- Úvodní matice věrnostních karet, navigace, TAGy, osobní zabezpečení, záloha běžných karet.

## Omezení ověření
- Provedena kontrola struktury projektu a ZIP. Plná Gradle kompilace a test na telefonu nejsou v tomto prostředí k dispozici.
