# Stokaret 1.4.6 – originální loga

V této verzi nejsou Action, Albert, Alza, Tesco ani ostatní spravovaná loga
ručně překreslena a v ZIPu nejsou ponechány staré falešné PNG fallbacky.

Při `preBuild` se spouští `refreshWikimediaLogosExact`, který stáhne přímo
originální soubory z Wikimedia Commons. Po buildu jsou loga uvnitř APK a
aplikace je používá offline.

Pevně zadané zdroje požadované uživatelem:
- Action:
  https://thumb.wikimedia.org/wikipedia/commons/thumb/4/45/Action_Nederland_Logo_2020.svg/3840px-Action_Nederland_Logo_2020.svg.png
- Albert:
  https://upload.wikimedia.org/wikipedia/commons/d/d1/Albert_Logo.png
- Alza.cz:
  https://upload.wikimedia.org/wikipedia/commons/thumb/1/1f/Alza.cz_logo.svg/3840px-Alza.cz_logo.svg.png
- Tesco:
  https://upload.wikimedia.org/wikipedia/commons/2/23/Tesco_logo.png

Další značky jsou načítány stejným principem přes Wikimedia Commons
Special:Redirect/file.

XXXLutz je výjimka: používá přímo obrázek dodaný uživatelem.
