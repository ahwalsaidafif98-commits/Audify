# Audify - Launcher Minecraft Bedrock (Android)

## Cara dapat APK
1. Taruh pack kamu (.mcpack/.mcaddon/.mcworld) di `app/src/main/assets/packs/`.
2. Buka folder ini di Android Studio lalu Build > Build APK, atau upload ke GitHub: workflow `Build Audify APK` menghasilkan APK di tab Actions > Artifacts.

## Fitur
- Tombol MAIN membuka Minecraft Bedrock (com.mojang.minecraftpe) yang sudah terpasang.
- Pack bawaan: ketuk "Pasang", Minecraft mengimpornya sendiri (sekali ketuk per pack).
- Tombol ♪ melayang di atas Minecraft: ketuk untuk panel sound (volume utama, volume tiap suara, tes suara).
- 6 sound bawaan launcher + impor sound sendiri (mp3/ogg/wav).
- Keybind kustom (keyboard/gamepad) untuk buka panel atau putar sound, lewat layanan Aksesibilitas.

## Pack bawaan
`Audify-Soundify.mcpack` = Resource Pack Bedrock hasil port sound dari mod Soundify (Fabric 1.21.8): 94 sound event vanilla (langkah, blok, hurt, chest, anvil, portal, dll) dan 298 file .ogg.
Tidak ikut: sound custom Soundify (suara ayun pedang, buka inventory, killstreak, dll) karena itu logika mod Java, butuh Behavior Pack + Script API.
Mod VCraft tidak punya sound (hanya HUD/GUI Java), jadi tidak di-port.

## Sound custom Soundify
Pasang dua pack bawaan: `Audify-Soundify` (RP, 260 event custom + 94 vanilla) dan `Audify-Soundify-BP` (BP script yang memicu sound: pukulan pedang/kapak/tool, crit, kill, killstreak, buka crafting table/furnace/anvil dll). Aktifkan keduanya di dunia kamu.
