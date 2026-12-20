# 1.3.0 • Harici dağıtım

`hud.enabled: true` ve `hud.hosting: external` ayarla. `/hunters reload` ile `plugins/Hunters/pack.zip` üretilir; dahili HTTP portu açılmaz. Bu ZIP’i yeniden sıkıştırmadan bir dosya sunucusuna yükle. `hud.public-url` alanına doğrudan ZIP indiren HTTPS adresini yaz ve tekrar `/hunters reload` çalıştır. URL boşsa klasik HUD kullanılır. Paket değişirse yeni ZIP'i tekrar yükle. İndirme sayfası veya oturum gerektiren link çalışmaz. `internal` modunda eski dahili sunucu ve proxy URL desteği sürer.

# Hunters – HUD güncellemesi
Paper 1.21.11, Java 21. Temel sürüm: 79e716b. Eski JAR ve ayarların yedeğini al. Sunucuyu kapat, eski Hunters JAR yerine yeni JAR'ı koy, yeniden başlat. İkisini aynı anda yükleme.

- config.yml: hud.enabled ve minimap.enabled true olsun. hud.public-url oyuncuların erişebildiği tam ZIP adresi olmalı (örn. https://oyun.example/hunters-hud.zip). Varsayılan HTTP sunucusu 8123 portundadır; NAT arkasındaki otomatik adres uzaktan çalışmayabilir. Ters proxy kullanabilirsin. Paket her başlatmada üretilir, eski bir ZIP sunma.
- Paket yüklüyken kalp dokuları lobi dahil gizlenir, HP gerçek canın yüzdesidir. Ek can altın renkle gösterilir. Paket yoksa normal kalpler ve klasik HUD kalır. Her oyuncuya zorunlu kılmak için önce paketin erişilebilirliğini test et, ardından hud.required: true kullan.
- Radar, yüklü chunk yüzeylerinden renkli arazi ve turuncu alan anahattı çizer. Kuzey yukarı; ok, menzildeki rakip, lider ve ikmal simgeleri gösterilir.
- Mod veya başka shader olmadan iki oyuncuyla test et: hasar/iyileşme, altın kalp, yön ve menzil, ölümde parçalı düşüş ve altı saniye sonra temizlik. Kozmetik efekt sabit renkli gövde ve oyuncu kafası kullanır, tam iskelet simülasyonu değildir.
- Derle: mvn package. Paket testi: java -cp target/classes checks/PackCheck.java
