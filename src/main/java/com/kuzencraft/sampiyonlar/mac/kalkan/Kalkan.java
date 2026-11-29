package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Vadi kalkanı, sunucu durumu (Ar-Ge 14 aşama K1; {@code docs/arge/14_vadi_kalkani.md}): maç kadrosundaki oyuncu, maç
 * kurulduğu andan ({@code /vadi baslat}, seçim) maç bitip Vadi'den dönene kadar başka modların etkisinden olabildiğince
 * korunur. Kurallar genel (ad alanı / izin listesi), belirli modlara özel kod yalnız {@link EkYuvalar}'da ve yumuşak.
 * <ul>
 *   <li>{@link EsyaKasasi}: eşyalar kalıcı kasaya ({@link #KASA}), sığmayanlar {@link #TASAN} → {@code /vadi kasa}.</li>
 *   <li>{@link StatArindirma}: yabancı değiştiriciler/tabanlar saklanır, maçta yabancı değiştirici eklenemez.</li>
 *   <li>{@link EtkiKalkani}: yabancı etkiler kalkar, maçta yabancı etki uygulanamaz.</li>
 *   <li>Moblar: {@code yerlesim/VadiAlaniSunucu} (ad alanından bağımsız bütün düşman moblar).</li>
 * </ul>
 * <b>Yaşam döngüsü:</b> {@link #kadroyaGir} ({@code Mac.baslat}: kadro kilitlenince, botlar dahil) → {@link #cik}
 * ({@code Mac.sifirla}: maç sonu Vadi'den dönüş, iptal, {@code /vadi bitir}; sunucu duruşunda çevrimiçi herkes). Kalkanda
 * olmak = {@link #KASA} eki: kalıcıdır, sunucu çökse de durur. Girişte ({@link #geldi}): maçta/seçimde kalan oyuncu kalkanda
 * kalır (yeni oyuncu nesnesinin haritası yeniden bayraklanır, girişte eklenenler süzülür); maç yoksa her şey geri verilir.
 * Ayarlar {@link KalkanAyarlari} ({@code kalkan.json → sunucu}).
 */
public final class Kalkan {
	private Kalkan() {}

	/** Kasa: eşyalar ve saklanan öznitelik hâli. */
	public record Kasa(List<EsyaKasasi.Yuva> esyalar, List<StatArindirma.Oznitelik> oznitelikler) {
		public static final Codec<Kasa> CODEC = RecordCodecBuilder.create(i -> i.group(
				EsyaKasasi.esnekListe(EsyaKasasi.Yuva.CODEC).optionalFieldOf("esyalar", List.of()).forGetter(Kasa::esyalar),
				EsyaKasasi.esnekListe(StatArindirma.Oznitelik.CODEC).optionalFieldOf("oznitelikler", List.of()).forGetter(Kasa::oznitelikler))
				.apply(i, Kasa::new));
	}

	/** Kalkan altındaki oyuncunun kasası (oyuncu verisine yazılır; varlığı = kalkanda). */
	public static final AttachmentType<Kasa> KASA = AttachmentRegistry.<Kasa>builder()
			.persistent(Kasa.CODEC)
			.copyOnDeath()
			.buildAndRegister(Sampiyonlar.id("vadi_kalkani"));

	/** Geri verirken envantere sığmayan eşyalar ({@code /vadi kasa} ile alınır). */
	public static final AttachmentType<List<ItemStack>> TASAN = AttachmentRegistry.<List<ItemStack>>builder()
			.persistent(EsyaKasasi.esnekListe(ItemStack.CODEC))
			.copyOnDeath()
			.buildAndRegister(Sampiyonlar.id("vadi_kalkani_tasan"));

	/** Kalkana girişte saklanan/kaldırılan sayılar (oyuncu başı ve maç toplamı). */
	public static final class Rapor {
		public int oyuncu, esya, kaliciDegistirici, geciciDegistirici, taban, etki;
		public final Set<String> adAlanlari = new TreeSet<>();

		void adAlani(String ad) {
			adAlanlari.add(ad);
		}

		void ekle(Rapor r) {
			oyuncu += r.oyuncu;
			esya += r.esya;
			kaliciDegistirici += r.kaliciDegistirici;
			geciciDegistirici += r.geciciDegistirici;
			taban += r.taban;
			etki += r.etki;
			adAlanlari.addAll(r.adAlanlari);
		}

		@Override
		public String toString() {
			return oyuncu + " oyuncu, " + esya + " eşya, " + kaliciDegistirici + " kalıcı + " + geciciDegistirici + " geçici değiştirici, "
					+ taban + " taban, " + etki + " etki; ad alanları " + adAlanlari;
		}
	}

	/** Bu maçta kalkana girişlerin toplamı. */
	private static final Rapor MAC_RAPORU = new Rapor();
	/** Kalkan süresince engellenen değiştirici/etki: ad alanı → sayı. */
	static final Map<String, Integer> ENGELLENEN_DEGISTIRICI = new TreeMap<>(), ENGELLENEN_ETKI = new TreeMap<>();
	/** Kalkan süresince engellenen binme ve blok etkileşimi ({@link BinmeKalkani}, {@link BlokEtkilesimi}): ad alanı/mod → sayı. */
	static final Map<String, Integer> ENGELLENEN_ETKILESIM = new TreeMap<>();
	/** Konsola bir kez yazılmış engellenen kimlikler (her tick eklemeye çalışan mod log'u boğmasın). */
	private static final Set<String> BILDIRILEN = new HashSet<>();

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, gonderici, server) -> geldi(handler.getPlayer()));
		ServerPlayerEvents.AFTER_RESPAWN.register((eski, yeni, canli) -> {
			if (yeni.hasAttached(KASA)) StatArindirma.bayrak(yeni, true); // ek kopyalandı; yeni haritanın bayrağı
		});
	}

	/**
	 * Kalkan altında mı? Vadi kalkanının <b>tek</b> "kalkanda mı" kaynağı ({@link KalkanKapsami#altinda} de bunu sorar): kasası
	 * var = maç kadrosu kilitlendi ({@code /vadi baslat}) ve maç bitip geri verilmedi. Yalnız sunucu iş parçacığı; ağ iş
	 * parçacığı {@link KalkanKapsami#korunuyor}'a bakar.
	 */
	public static boolean kalkanda(ServerPlayer p) {
		return p.hasAttached(KASA);
	}

	/**
	 * Kasanın çalışan kopyası (Ar-Ge 15 F1: kasa atomik). Giriş ve çıkış her adımda <b>önce</b> bunu oyuncu verisine yazar
	 * ({@link #yaz}), <b>sonra</b> yuvaya dokunur: bir aşama yarıda hata atsa da (başka modun ek yuvası, etki kancası,
	 * öznitelik mixin'i) her eşya ya kasada (kayıtlı) ya da hâlâ yerindedir; kayıp olmaz. Ek, oyuncu verisiyle birlikte
	 * kaydedilir: sunucu araya düşse de diskteki hâl tutarlıdır.
	 */
	static final class Kayit {
		final ServerPlayer p;
		final List<EsyaKasasi.Yuva> esyalar;
		List<StatArindirma.Oznitelik> oznitelikler;

		Kayit(ServerPlayer p, Kasa k) {
			this.p = p;
			esyalar = new ArrayList<>(k != null ? k.esyalar() : List.of());
			oznitelikler = k != null ? k.oznitelikler() : List.of();
		}

		/** Kasayı oyuncu verisine yazar (varlığı = kalkanda). */
		void yaz() {
			p.setAttached(KASA, new Kasa(List.copyOf(esyalar), List.copyOf(oznitelikler)));
		}

		/** Geri verirken sığmayan eşya taşan listesine ({@link #TASAN}). */
		void tasanaEkle(ItemStack s) {
			List<ItemStack> hepsi = new ArrayList<>(p.getAttachedOrElse(TASAN, List.of()));
			hepsi.add(s);
			p.setAttached(TASAN, List.copyOf(hepsi));
		}
	}

	/** Maç kadrosu kilitlendi ({@code Mac.baslat}): herkes kalkana; konsola maç başı özeti. Bir oyuncunun hatası maçı durdurmaz. */
	public static void kadroyaGir(List<ServerPlayer> kadro) {
		for (ServerPlayer p : kadro) KalkanHatasi.calistir(p, "kalkana giriş", () -> gir(p, true));
		Sampiyonlar.LOGGER.info("Vadi kalkanı: maç başı {}", MAC_RAPORU);
	}

	/**
	 * Kalkana girer. Zaten kalkandaysa (yeniden bağlanma) eski kasaya ekler: önce saklanan asıl hâl korunur.
	 * Sıra: eşyalar (zırh/ek yuva değiştiricileri kaynağıyla gider), etkiler (etki değiştiricileri onlarla gider), statlar.
	 * Her aşama kendi hata kalkanında ({@link KalkanHatasi}): hata atan aşama yarıda kalır, sonrakiler sürer; kasa her
	 * boşaltmadan önce yazılır ({@link Kayit}).
	 */
	static void gir(ServerPlayer p, boolean ilk) {
		boolean yeniden = p.hasAttached(KASA);
		Kayit kayit = new Kayit(p, p.getAttached(KASA));
		Rapor r = new Rapor();
		kayit.yaz(); // kalkan kaydı önce: aşağıdakiler yarıda kalsa da oyuncu kalkanda, maç sonunda cik kasadakini geri verir
		if (KalkanAyarlari.esyaKasasi()) KalkanHatasi.calistir(p, "eşya kasası", () -> EsyaKasasi.topla(p, yeniden, kayit, r));
		KalkanHatasi.calistir(p, "etki temizliği", () -> {
			KalkanHatasi.testNoktasi("etki");
			EtkiKalkani.temizle(p, r);
		});
		if (KalkanAyarlari.statArindirma()) {
			KalkanHatasi.calistir(p, "stat arındırma", () -> {
				KalkanHatasi.testNoktasi("stat");
				StatArindirma.arindir(p, kayit, r);
			});
		}
		KalkanHatasi.calistir(p, "stat bayrağı", () -> StatArindirma.bayrak(p, true));
		r.oyuncu = ilk ? 1 : 0;
		MAC_RAPORU.ekle(r);
		if (!ilk && r.esya + r.kaliciDegistirici + r.geciciDegistirici + r.taban + r.etki > 0) {
			Sampiyonlar.LOGGER.info("Vadi kalkanı: {} yeniden bağlandı, girişte eklenenler süzüldü: {}", p.getScoreboardName(), r);
		}
		// Bilgi satırı tek: KalkanBildirimi.girdi (KalkanKapsami taraması, tick sonunda) saklananları sayıp yazar
	}

	/** Bilgi satırı için: kasadaki eşya ve saklanan stat (kalıcı değiştirici + taban) sayısı; kalkanda değilse null. */
	static int[] saklananlar(ServerPlayer p) {
		Kasa k = p.getAttached(KASA);
		if (k == null) return null;
		int stat = 0;
		for (StatArindirma.Oznitelik o : k.oznitelikler()) stat += o.degistiriciler().size() + (o.tabanDegisti() ? 1 : 0);
		return new int[] {k.esyalar().size(), stat};
	}

	/**
	 * Kalkandan çıkar: statlar, sonra eşyalar geri (bayrak önce kalkar). Sığmayanlar {@link #TASAN}'a. Kasadan bir eşya ancak
	 * yerine, envantere ya da taşan listesine konduktan sonra silinir ({@link EsyaKasasi#geriVer} eşya eşya yazar); kasa en
	 * son kalkar.
	 */
	public static void cik(ServerPlayer p) {
		Kasa k = p.getAttached(KASA);
		if (k == null) return;
		Kayit kayit = new Kayit(p, k);
		int tasanOnce = p.getAttachedOrElse(TASAN, List.of()).size();
		KalkanHatasi.calistir(p, "çıkış: stat bayrağı", () -> StatArindirma.bayrak(p, false));
		if (!kayit.oznitelikler.isEmpty()) {
			KalkanHatasi.calistir(p, "çıkış: statlar", () -> StatArindirma.geriYaz(p, kayit.oznitelikler));
			kayit.oznitelikler = List.of();
			kayit.yaz();
		}
		KalkanHatasi.calistir(p, "çıkış: eşyalar", () -> EsyaKasasi.geriVer(p, kayit));
		// geriVer yarıda kaldıysa (beklenmedik hata) kalanlar silinmez, taşan listesine: /vadi kasa ile alınır
		for (EsyaKasasi.Yuva y : List.copyOf(kayit.esyalar)) {
			if (!y.esya().isEmpty()) kayit.tasanaEkle(y.esya().copy());
			kayit.esyalar.remove(y);
		}
		p.removeAttached(KASA);
		int tasan = p.getAttachedOrElse(TASAN, List.of()).size() - tasanOnce;
		if (tasan > 0) Sampiyonlar.LOGGER.info("Vadi kalkanı: {} için {} eşya envantere sığmadı, taşan listesinde", p.getScoreboardName(), tasan);
		// Bilgi satırı ("kalkan kalktı") KalkanBildirimi.cikti'da: çevrimiçiyse kapsam taraması, maç yokken girişte geldi
		if (!(p instanceof FakePlayer) && tasan > 0) tasanBildir(p, p.getAttachedOrElse(TASAN, List.of()).size());
	}

	private static void tasanBildir(ServerPlayer p, int adet) {
		String komut = "/" + KomutDili.yol(KomutDili.dil(p), "vadi kasa");
		p.sendSystemMessage(Component.translatable("sampiyonlar.kasa.tasan", adet, komut).withStyle(style -> style.withColor(ChatFormatting.GOLD)
				.withClickEvent(new ClickEvent.RunCommand(komut)).withHoverEvent(new HoverEvent.ShowText(Component.literal(komut)))));
	}

	/**
	 * Giriş ({@code JOIN}, oyuncu verisi okunmuş): maçta/seçimde kalkanda kalır (yeni oyuncu nesnesinin haritası hemen
	 * bayraklanır, girişte başka modların eklediği eşya/değiştirici/etki bir sonraki tick süzülür); maç yoksa (maç bitti,
	 * sunucu çöktü) her şey hemen geri: kalkan kapsamı taramasına hiç "kalkanda" görünmez.
	 */
	static void geldi(ServerPlayer p) {
		if (!kalkanda(p)) {
			if (!p.getAttachedOrElse(TASAN, List.of()).isEmpty()) {
				VadiBoyutu.girisSonrasi(() -> {
					if (!p.isRemoved() && !p.hasDisconnected()) tasanBildir(p, p.getAttachedOrElse(TASAN, List.of()).size());
				});
			}
			return;
		}
		if (Mac.mactaMi(p) || Mac.secimde(p)) {
			StatArindirma.bayrak(p, true);
			VadiBoyutu.girisSonrasi(() -> {
				if (!p.isRemoved() && !p.hasDisconnected() && kalkanda(p)) gir(p, false);
			});
			return;
		}
		Sampiyonlar.LOGGER.info("Vadi kalkanı: {} maç dışındayken girdi (maç bitmiş ya da sunucu kapanmış), kasası geri veriliyor", p.getScoreboardName());
		cik(p);
		if (!(p instanceof FakePlayer)) KalkanBildirimi.cikti(p);
		com.kuzencraft.sampiyonlar.mac.yerlesim.VadiDisiSampiyon.kadroDondu(p); // yerleştirilmiş Vadi: maç sonunun şampiyon bırakması
	}

	/**
	 * {@code /vadi kasa}: taşan eşyalardan envantere sığanları verir. @return hata kodu ({@code Ceviri.kod}) ya da null
	 */
	public static String tasanAl(ServerPlayer p) {
		if (kalkanda(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.kasa.kalkanda");
		List<ItemStack> tasan = p.getAttachedOrElse(TASAN, List.of());
		if (tasan.isEmpty()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.kasa.bos");
		List<ItemStack> kalan = EsyaKasasi.tasanVer(p, tasan);
		if (kalan.isEmpty()) p.removeAttached(TASAN);
		else p.setAttached(TASAN, List.copyOf(kalan));
		p.sendSystemMessage(Component.translatable("sampiyonlar.kasa.alindi", tasan.size() - kalan.size(), kalan.size()).withStyle(ChatFormatting.DARK_AQUA));
		return null;
	}

	/** Mixin kapıları: engellenen değiştirici/etki sayılır; kimlik ilk kez görülünce konsola. */
	static void engellendi(Map<String, Integer> sayac, String adAlani, String kimlik) {
		sayac.merge(adAlani, 1, Integer::sum);
		if (BILDIRILEN.add(kimlik)) Sampiyonlar.LOGGER.info("Vadi kalkanı: {} engellendi (kalkan altındaki oyuncuya)", kimlik);
	}

	/** Maç sonu özeti (konsol) ve sayaçlar sıfırlanır. */
	private static void macSonu() {
		if (MAC_RAPORU.oyuncu > 0 || !ENGELLENEN_DEGISTIRICI.isEmpty() || !ENGELLENEN_ETKI.isEmpty() || !ENGELLENEN_ETKILESIM.isEmpty()) {
			Sampiyonlar.LOGGER.info("Vadi kalkanı: maç sonu. Girişte: {}. Maçta engellenen değiştirici {}, etki {}, binme/blok etkileşimi {}; ek yuva modları {}",
					MAC_RAPORU, ENGELLENEN_DEGISTIRICI, ENGELLENEN_ETKI, ENGELLENEN_ETKILESIM, EkYuvalar.kaynakAdlari());
		}
		sifirla();
	}

	private static void sifirla() {
		MAC_RAPORU.oyuncu = MAC_RAPORU.esya = MAC_RAPORU.kaliciDegistirici = MAC_RAPORU.geciciDegistirici = MAC_RAPORU.taban = MAC_RAPORU.etki = 0;
		MAC_RAPORU.adAlanlari.clear();
		ENGELLENEN_DEGISTIRICI.clear();
		ENGELLENEN_ETKI.clear();
		ENGELLENEN_ETKILESIM.clear();
		BILDIRILEN.clear();
	}

	/** Sunucu duruyor: bellekteki maç gidiyor, çevrimiçi kalkanlılar şimdi geri alır (çevrimdışılar girişte). */
	private static void sunucuDur(MinecraftServer server) {
		if (server != null) {
			for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
				if (kalkanda(p)) KalkanHatasi.calistir(p, "sunucu duruşu: kalkandan çıkış", () -> cik(p));
			}
		}
		sifirla();
	}

	/** Testler için: maçta engellenen binme + blok etkileşimi sayısı. */
	public static int engellenenEtkilesim() {
		return ENGELLENEN_ETKILESIM.values().stream().mapToInt(Integer::intValue).sum();
	}

	/** Testler için: maçın engellenen sayıları (değiştirici + etki). */
	public static int engellenenSayisi() {
		return ENGELLENEN_DEGISTIRICI.values().stream().mapToInt(Integer::intValue).sum() + ENGELLENEN_ETKI.values().stream().mapToInt(Integer::intValue).sum();
	}

	static {
		// Sıfırlama defteri: maç sonunda özet + sayaçlar (oyuncular Mac.sifirla'da tek tek çıkar), sunucu duruşunda herkes çıkar
		MacDurumu.kaydet("Kalkan", MacDurumu.NORMAL, null, b -> macSonu(), b -> sunucuDur(b.server()));
	}
}
