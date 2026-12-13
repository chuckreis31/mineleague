package com.kuzencraft.sampiyonlar.champion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Bir şampiyonun temel tanımı. Her şampiyon 4 yetenek yuvası taşır:
 * 0 = 1. yetenek, 1 = 2. yetenek, 2 = 3. yetenek, 3 = ulti.
 * Durumu (yük, aktif süreler vb.) oyuncu başına oluşturulan {@link #yeniVeri()} nesnesinde tutar.
 */
public abstract class Champion {
	private final String id;
	private final String ad;

	protected Champion(String id, String ad) {
		this.id = id;
		this.ad = ad;
	}

	public String id() {
		return id;
	}

	public String ad() {
		return ad;
	}

	/** Yeteneklerin görünen adları (4 adet). */
	public abstract String[] yetenekAdlari();

	/** Seçim ekranında adın altında görünen kısa rol (ör. "Nişancı · Avcı"). */
	public abstract String rol();

	/** Seçim ekranındaki ipuçlarında görünen yetenek açıklamaları (4 adet). */
	public abstract String[] yetenekAciklamalari();

	/** Yuvalardan bağımsız pasif (yoksa null): {ad, açıklama}. */
	public String[] pasif() {
		return null;
	}

	/**
	 * Yeteneğin nişan türü ve menzili (istemcide tuş basılıyken gösterilen menzil göstergesi).
	 * @param aktifSureler HUD aktif süreleri (ör. kasırga hazırken menzil uzar); null olabilir
	 */
	public Nisan nisan(int slot, int[] aktifSureler) {
		return Nisan.YOK;
	}

	/**
	 * Sunucuda (botlar) oyuncunun durumuyla gösterge: varsayılan {@link #nisan(int, int[])} + HUD aktif süreleri. Gösterge
	 * HUD'da görünmeyen bir duruma bağlıysa (dönüşümlü şampiyonun formu: {@link Donusum}) bunu da ez.
	 */
	public Nisan nisan(int slot, PlayerState durum) {
		return nisan(slot, hudAktifSureler(durum));
	}

	/**
	 * Oynandığı LoL pozisyonları ({@code ust/orman/orta/alt/destek}; ilki ana rol): json {@code "roller"}. Botların
	 * şampiyon havuzu bundan kurulur. json'da yoksa eski tür eşlemesi ({@code botlar.json → roller}).
	 */
	public java.util.List<String> roller() {
		var v = lol();
		if (v != null) {
			java.util.List<String> l = v.roller();
			if (!l.isEmpty()) return l;
		}
		return com.kuzencraft.sampiyonlar.mac.Botlar.turRolleri(this);
	}

	/** LoL verisi (yoksa null). */
	public com.kuzencraft.sampiyonlar.stat.LolVeri.Sampiyon lol() {
		return com.kuzencraft.sampiyonlar.stat.LolVeri.get(id);
	}

	/** LoL verisindeki mesafe (blok), 1. derece; göstergeler için. */
	protected double lolBlok(int slot, String anahtar) {
		var v = lol();
		return v == null ? 0 : v.yetenek(slot).blok(anahtar, 1);
	}

	/** Yuvanın temel bekleme süresi (tick). 0 = pasif yetenek, tuşla kullanılmaz. */
	public abstract int temelBekleme(int slot);

	/** Kullanım anındaki gerçek bekleme süresi; ulti gibi durumlar kısaltabilir. */
	public int bekleme(int slot, PlayerState durum) {
		if (durum != null && durum.statlar != null) {
			var y = durum.yetenekVerisi(slot); // dönüşümlüde şu anki formun (Parti 21)
			if (y != null && y.var("bekleme")) return (int) Math.round(y.bekleme(durum.derece(slot)) * 20);
		}
		return temelBekleme(slot);
	}

	/**
	 * Yetenek bekleme süresindeyken bile tekrar basılabilir mi? (ör. alanı erken patlatmak için ikinci basış)
	 * true dönerse {@link #kullan} çağrılır; orada false dönmek bekleme süresine dokunmaz.
	 */
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return false;
	}

	/**
	 * Evrensel hedefli yetenek mi: maçta hedefi oyuncu haritadan seçer ({@link HaritaHedefi}). Hedefi kendisi seçen yedek
	 * ("yoksa canı en az olan") yazma.
	 */
	public HaritaHedefi.Tur haritaHedefi(int slot) {
		return HaritaHedefi.Tur.YOK;
	}

	/**
	 * Haritadaki bütün rakip şampiyonlara vuran hedefsiz ulti (Ağıt) mi: rakip başına ham büyü hasarı, değilse 0. Bot böyle
	 * yeteneği yakın dövüşte değil, güvendeyken öldüreceği rakibe ve hortlakken atar ({@code BotYetenek.evrenselDene}).
	 */
	public double evrenselHasar(PlayerState durum, int slot) {
		return 0;
	}

	/**
	 * Bu şampiyona özel bot kuralı ({@code mac/BotKurali}: kanallı ulti, kart seçimi, ışınlanma gibi genel bot kararının yetmediği
	 * yerler); <b>bot başına yeni örnek</b> döner, kuralı yoksa null. Kural kodu şampiyon sınıfına gömülmez: ayrı sınıfta durur.
	 */
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return null;
	}

	/**
	 * Basılı tutulabilir mi (LoL "tut" biçimi; ör. Kurt Avcı'nın Çene'si: tut = hedefin arkasına atla)? true ise istemci
	 * göstergeyi beklemeden basınca atar ve bırakınca {@link #tusBirakildi} bildirir.
	 */
	public boolean tutulabilir(int slot) {
		return false;
	}

	/** {@link #tutulabilir} bir yeteneğin tuşu bırakıldı. */
	public void tusBirakildi(ServerPlayer oyuncu, PlayerState durum, int slot) {}

	/**
	 * Yuvanın <b>bu basışı</b> LoL'de hareket yeteneği ("movement spell": kendi atılması, ışınlanması, sıçraması; isabette
	 * atılan Halat/Bandaj/Zirve Kılıcı da) mı? true ise köklü ya da yere bağlıyken kullanılamaz: {@link AbilityManager}
	 * yeteneği hiç çalıştırmaz, bekleme/bedel harcanmaz ({@link AtilmaEngeli}). Durum değişkeni olan yuvalar (ikinci basışta
	 * atılan, ilk basışta atılmayan) durumu sorar. Kaynak: şampiyonun wiki sayfasındaki "Counters → Grounded: Disabled"
	 * (yere bağlılık ve kök aynı listeyi engeller: wiki Root, Ground). {@link Hareket#atil} vb. kullanan yeni yetenek bunu
	 * bildirmezse emniyet ({@link AtilmaEngeli#baslatabilir}) atılmayı başlatmaz ama yetenek harcanır ve uyarı loglanır.
	 */
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return false;
	}

	/** Oyuncu başına şampiyon verisi. */
	public Object yeniVeri() {
		return null;
	}

	/**
	 * Yeteneği kullan. Başarılıysa true döner ve bekleme süresi başlar.
	 * @param yon oyuncunun WASD yönü (yatay, normalize; tuşa basılmıyorsa sıfır)
	 */
	public abstract boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon);

	/** Oyuncu bu şampiyonu bıraktığında (başka şampiyon seçti ya da /sampiyon birak). Kalıcı değişiklikleri geri al. */
	public void birakildi(ServerPlayer oyuncu) {}

	/**
	 * Maç başında ve sonunda her şampiyon için bir kez çağrılır ({@link MacTemizligi}). Bu şampiyonun bütün oyuncular için
	 * ortak (static) kayıtlarını (işaretler, duvarlar) ve oyunculara yazdığı kalıcı verileri (attachment, ör. biriken güç)
	 * sıfırla. Oyuncunun kendi durumu ayrıca yeniden kurulur ({@link #birakildi} + yeni {@link #yeniVeri}); ortak
	 * yardımcıların (Alan, Mermi, KitleKontrol...) kayıtları da orada temizlenir, burada yazmaya gerek yok.
	 * @param oyuncular maça katılan (çevrimiçi) oyuncular
	 */
	public void macTemizligi(java.util.List<ServerPlayer> oyuncular) {}

	/** Her sunucu tick'inde çağrılır. */
	public void tick(ServerPlayer oyuncu, PlayerState durum) {}

	/** Oyuncu bir canlıya hasar verdikten sonra çağrılır (yakın dövüş ve ok dahil). */
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {}

	/** HUD'daki şampiyona özel sayaç (ör. yük sayısı). */
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return 0;
	}

	/**
	 * Kaynak çubuğunun yerinde gösterilecek pasif yük (Ar-Ge 17 A2; ör. Öfke): yalnız json kaynağı çubuksuz (YOK, CAN)
	 * şampiyonda sorulur, alt panelde ve başın üstündeki çubukta aynı çizilir ({@code stat/KaynakCubugu}). null = çubuk yok.
	 */
	public com.kuzencraft.sampiyonlar.stat.KaynakCubugu.Yuk kaynakYuku(ServerPlayer oyuncu, PlayerState durum) {
		return null;
	}

	/** Yük sayısı yetenek barının solunda yazı olarak gösterilecekse etiketi (ör. "✦ 12 Güç"); null = gösterme. */
	public String hudYukEtiketi(int yuk) {
		return null;
	}

	/** Beklemesi olmayan pasif. */
	protected static final int[] PASIF_BEKLEMESIZ = {0, 0};

	/**
	 * {@link #pasifBeklemesi} için ortak hesap (Ar-Ge 23 A17): pasifin hazır olacağı oyun zamanından {kalan, toplam} tick.
	 * Hazırsa beklemesiz. Toplam, bekleme sonradan kısaldıysa da kalandan küçük olmaz (saat gölgesi taşmasın).
	 * @param toplamTick pasifin tam beklemesi (json'dan, tick)
	 */
	protected static int[] kalanBekleme(long hazir, long simdi, long toplamTick) {
		long kalan = hazir - simdi;
		if (kalan <= 0) return PASIF_BEKLEMESIZ;
		int k = (int) Math.min(kalan, Integer.MAX_VALUE);
		return new int[] {k, (int) Math.max(k, Math.min(toplamTick, Integer.MAX_VALUE))};
	}

	/**
	 * Pasif yuvasının beklemesi (Ar-Ge 23 A7; LoL'deki pasif ikonu üstündeki saat gölgesi): {kalan, toplam} tick. Varsayılan
	 * beklemesiz; beklemeli pasifi olan şampiyon kendi sayacını döndürür (HUD çizimi değil, yalnız veri). Alt panel
	 * {@code StatPayload.pasifKalan/pasifToplam} ile çizer.
	 */
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		return PASIF_BEKLEMESIZ;
	}

	/**
	 * Pasif yuvasının sağ altında yazılacak yük (Ar-Ge 23 A7): {@link #hudYuk} verisi, şampiyon onu sayaç olarak gösteriyorsa
	 * ({@link #hudYukEtiketi} null değil); 0 = yazılmaz. Etiket metni yuvanın ipucunda kalır.
	 */
	public int pasifYuku(int yuk) {
		return yuk > 0 && hudYukEtiketi(yuk) != null ? yuk : 0;
	}

	/** Her yuva için aktif etkinin kalan süresi (tick); HUD'da altın çerçeve ve geri sayım olarak görünür. */
	public int[] hudAktifSureler(PlayerState durum) {
		return new int[4];
	}

	/**
	 * Dünyadaki HER hasar olayında çağrılır (kimin verdiği fark etmez).
	 * Takım arkadaşı etkileşimli pasifler için (ör. işaretleri patlatma).
	 */
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {}

	/**
	 * Dünyadaki HER ölümde çağrılır (ruh toplama, öldürünce sıfırlanan bekleme gibi pasifler için); maçta "ölen" (izleyici
	 * olan) şampiyon oyuncular için de ({@link AbilityManager#olumBildir}: o anda canı 0, henüz izleyici değil).
	 * Maçta ölü şampiyon izleyicidir ve {@code isAlive()} doğrudur: çevredeki oyunculara etki veren gövde
	 * {@code p.isSpectator()} olanı atlasın.
	 */
	public void oldu(LivingEntity olen, DamageSource kaynak) {}

	/**
	 * Bu şampiyonun oyuncusu öldü (maçta: izleyici olmadan hemen önce; maç dışında gerçek ölüm). Ortak yardımcılar
	 * {@link AbilityManager#oyuncuOldu}'da kesildi: kanal ({@code kesilince} çalıştı), atılma ve gecikmeli işler
	 * ({@link Zamanlayici}) durdu, <b>geri çağrıları çalışmayacak</b>. Burada süren yetenek durumunu bitir: aktif pencere,
	 * bekleyen etki, "atılıyor / kanalda / şarj oluyor" bayrakları, tick'te geri sayan süreler ve bunların süreli
	 * görselleri; yoksa oyuncu dirilince kaldığı yerden sürer. Kalıcı yükler, şarjlar, yoldaş/tuzak ve beklemeler kalır.
	 */
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {}

	/** Bu şampiyonun oyuncusu geri çağırmayı tamamladı, üsse ışınlanmadan hemen önce (LoL "on Recall complete"). */
	public void geriCagirildi(ServerPlayer oyuncu, PlayerState durum) {}

	/**
	 * Bu şampiyonun oyuncusu bir katılım (öldürme ya da asist) aldı: {@code olen}'e {@code tickOnce} tick önce hasar
	 * vermişti (bkz. {@link Katilim}). Maçta ölen oyuncular için de çağrılır.
	 */
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {}

	// --- Otomatik saldırı kancaları (bkz. OtomatikSaldiri) -------------------------------------------------

	/** Otomatik saldırı başlamadan: false → saldırı yapılmaz (ör. roket için mana yok). Bedeli burada düşebilir. */
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return true;
	}

	/** Otomatik saldırının saldırı gücü çarpanı (ör. roketler ×1.1). */
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return 1;
	}

	/**
	 * Bu hedefe karşı otomatik saldırı menziline eklenen mesafe (blok); ör. Şerif Nişancı tuzağa/ağa yakalanmış hedefe
	 * daha uzaktan vurur. Hedef ararken {@link #azamiEkSaldiriMenzili} kadar uzağa bakılır.
	 */
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return 0;
	}

	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return 0;
	}

	/** Her hedefe geçerli ek otomatik saldırı menzili (istemcideki menzil halkası; ör. Taş Dev'in güçlendirmesi). */
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return 0;
	}

	/**
	 * Otomatik saldırı uzaktan mı (mermiyle) atılır? Varsayılan: LoL verisindeki menzil 250'den büyükse. Seviyeyle uzak
	 * saldırıya geçen şampiyon (Ak Melek 6. seviyede) geçersiz kılar. (Parti 14)
	 */
	public boolean uzakSaldiri(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return durum.statlar != null && !durum.statlar.yakin();
	}

	/** Uzak menzilli otomatik saldırının mermi görseli ({@link GorselEfekt} STIL_*) ve boyutu. */
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return GorselEfekt.STIL_OTOMATIK;
	}

	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		return 0.35;
	}

	/**
	 * Normal vuruşun şarjörü (Parti 17: Dört Kurşun, Saçma Haydut); null = sınırsız. Mermi yokken ya da dolum sürerken
	 * vuruş başlamaz; her vuruş bir mermi harcar ({@link Cephane#harca}, {@link #saldiriyaIzin}'den sonra): şampiyonun
	 * kancaları {@link Cephane#sonSira} ile kaçıncı mermi olduğunu okur.
	 */
	public Cephane cephane(PlayerState durum) {
		return null;
	}

	/**
	 * Şarjörün son mermisi özel mi (Dört Kurşun'un 4. kurşunu hep kritik)? true ise HUD son mermiyi ayrı renkte çizer ve
	 * sıradaki mermi o iken ekranın iki yanı hafifçe kızarır ({@code client/CephaneHud}, {@code client/KendiDurumHud}).
	 */
	public boolean sonMermiOzel() {
		return false;
	}

	/**
	 * Sol tık (normal vuruş tuşu) şu an düz vuruş yerine bu yeteneği yeniden kullanır mı (ör. Büyük Final kanalında kurşun);
	 * -1 = hayır. İstemciye {@link VurusDurumu} ile gider; sol tık o yuvanın tuşuna basılmış gibi yetenek paketi yollar
	 * (aynı {@code PaketSiniri} sınırı, sunucuda aynı denetimler). Botlar bunu kullanmaz.
	 */
	public int solTikYuvasi(ServerPlayer oyuncu, PlayerState durum) {
		return -1;
	}

	/** Bu normal vuruş her durumda kritik mi (Dört Kurşun'un 4. kurşunu)? Kritik hasarı eşya/şampiyon çarpanıyla hesaplanır. */
	public boolean zorunluKritik(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return false;
	}

	/**
	 * Uzak normal vuruşu şampiyon kendisi mi atar (Saçma Haydut'un saçma konisi)? true: motorun tek mermisi atılmaz; hasar,
	 * isabet etkileri ({@link com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri#saldiriIsabeti}) ve görsel şampiyonda. Saldırı
	 * zamanlayıcısı, cephane, sis ve geri çağırma iptali motorda kalır. @param hasar motorun hesapladığı vuruş hasarı
	 * (kritik ve {@link #saldiriCarpani} dahil)
	 */
	public boolean ozelUzakSaldiri(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		return false;
	}

	/**
	 * Otomatik saldırı hedefe ulaştı ve hasarı işlendi. @param hasar hattan önceki ham hasar (kritik dahil)
	 * @param kritik vuruş kritik miydi. Ek vuruş ({@code OtomatikSaldiri.ekVurus}), alan hasarı, isabette gerçek hasar için.
	 */
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {}
}
