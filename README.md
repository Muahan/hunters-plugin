# Hunters 1.3.0 • Paper 1.21.11 / Java 21

`mvn clean package` → `target/hunters-plugin-1.3.0.jar`. Sunucuyu durdur, yedek al, eski JAR yerine bunu `plugins/` altına koy. v3 config dosyanı silme; yeni anahtarları `src/main/resources/config.yml` örneğinden mevcut bölümlere ekleyebilirsin. Eski sürüm dünya sınırını küçük bıraktıysa yalnızca oyun dünyasında yöneticinin belirlediği normal genişliğe geri getir. Bu sürüm dünya sınırını değiştirmez.

- Atölye: silahla Shift + sağ tık. Takılı parçaya sol tık sökme, sağ tık değiştirme seçimi. Ardından envanterden yeni parçaya tıkla. Başka bir silaha tıklayarak hedefi değiştir. Dolu envantere sığmayan parça yere düşer.
- Koşu 10 puan/sn, tırmanış tam havuzu `parkour.climb-max-ticks` içinde kullanır. 40 tick dinlenince 12 puan/sn dolar. Tükenince %20'de tekrar koşabilirsin. `stamina.*` ile ayarla.
- Alan serbest geçişli. Aktif turda dışarıda saniyede `border.initial-damage`, faz başlayınca fazın `damage` değeri uygulanır. `border.move-distance` merkez kayması; 0 sabitler. Küçülmede yeni alan eski karenin içinde kalır, aynı boyutta faz da hareket edebilir. `minimap.auto-zoom` alanı sığdırır; yüklenmemiş chunk'lar koyu renktir.

## Yeni ozellikler (v1.2.0)
- **Airdrop**: Aktif turda sinir icinde rastgele noktaya parasutlu sandik iner.
  Icerik: Efsanevi havuz + `loot.yml` -> `airdrop-bonus` garantili itemler.
  Zamanlama `config.yml` -> `airdrop.*` altindan ayarlanir.
- **Yedek mermi**: Silahlarda `sarjor / yedek` sistemi. Sandiklardan cikan
  `Mermi Kutusu` (+24) ve `Buyuk Mermi Kutusu` (+60) sag tikla kullanilir.
  Yedek dolunca veya silah yoksa uyari verir.
- **Silah eklentileri**: `hunters:attachment_scope`, `suppressor`, `extended_mag`,
  `laser`, `grip`, `power_core`. Sandiklardan cikar; silahi elinde tutup
  **SHIFT + sag tik** (veya eklenti itemiyle sag tik) etkilesimli menuyu acar.
  Menude yuvaya tiklayarak eklenti sokulur, envanterdeki eklentiye tiklayarak
  takilir, baska bir silaha tiklayarak hedef silah degistirilir.
- **Kill feed + Kill leader**: Sag ustte kill akisi ve mevcut kill lideri.
  Kill serisi (3/5/8/12/16/20) ve yeni lider duyurulari yapilir.
- **Resource pack + core shader HUD**: Eklenti kendi resource pack'ini uretir
  (1.21.11, pack format 75, `rendertype_text` shader override, bitmap font) ve
  dahili HTTP sunucusundan sunar. Paket yuklu oyuncular icin:
  - sag ustte minimap (kendisi, dusmanlar, airdrop sandiklari, kill lideri)
  - sag ustte kill feed + kill lideri + koordinatlar
  - ust ortada banner'lar (geri sayim, tur baslangici, airdrop, zafer) - `/title` yerine
  - alt ortada silah/mermi, kanca, stamina ve olay bildirimleri
  Paket yuklu degilse eski actionbar/bossbar/title sistemi kullanilir.

## Komutlar (hunters.admin)
- `/hunters start` / `stop` - turu baslat / bitir
- `/hunters setlobby` / `setcenter` - lobi ve sinir merkezini ayarla
- `/hunters stats [oyuncu]` - istatistikler
- `/hunters gun <pistol|smg|rifle|shotgun|sniper> [1-5]` - silah ver
- `/hunters attachment <scope|suppressor|extended_mag|laser|grip|power_core>` - eklenti ver
- `/hunters ammo [small|large] [adet]` - yedek mermi kutusu ver
- `/hunters airdrop [x y z]` - airdrop cagir
- `/hunters testchest [common|rare|epic]` - onunde test sandigi koy
- `/hunters items` - tum ozel itemler
- `/hunters reload` - yapilandirma, mesajlar ve HUD paketini yenile

## HUD resource pack ayarlari (`config.yml`)
    hud:
      enabled: true
      hosting: internal     # external için HUD-TR.md
      port: 8123            # dahili HTTP sunucusu portu (hud.public-url bosken kullanilir)
      public-url: ""        # or. "https://ornek.com/hunters-hud.zip" (proxy/alan adi icin)
      required: false
      pack-format: 75       # Minecraft 1.21.11 resource pack formati
    minimap:
      enabled: true
      range: 64             # minimap yaricapi (blok)
    killfeed:
      enabled: true
      lines: 5
      duration-seconds: 8
    attachments:
      max-slots: 3
