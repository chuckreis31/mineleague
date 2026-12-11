package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Kitle kontrol (CC) etkileri ve hedef seçimi.
 * Hepsi geçici öznitelik değiştiricileriyle yapılır; dünya kaydına yazılmaz, bir şey "takılı" kalmaz.
 * <ul>
 *   <li>Sersemletme: hareket edemez, zıplayamaz, saldıramaz, yetenek kullanamaz. Yaratıklar hedefini kaybeder.</li>
 *   <li>Kökleme: hareket edemez ve zıplayamaz ama saldırabilir, yetenek kullanabilir.</li>
 *   <li>Yavaşlatma: hareket hızı yüzde olarak düşer.</li>
 *   <li>Susturma: yetenek kullanamaz ama hareket edip saldırabilir.</li>
 *   <li>Havaya kaldırma: yukarı fırlatılır, havadayken sersemlemiş sayılır ({@link #havadaMi}).</li>
 *   <li>Büyüleme: kaynağa doğru yavaşça yürür, saldıramaz/yetenek kullanamaz.</li>
 *   <li>Yanma: saniyede bir hasar (oyuncu kaynaklı).</li>
 *   <li>Korku: kaynaktan uzağa kaçar, saldıramaz/yetenek kullanamaz.</li>
 *   <li>Dönüşüm (LoL polimorf): zararsız bir hayvancığa döner: küçülür, susturulur ve silahsızlanır (saldıramaz), hareket
 *       hızı sabit miktarda düşer ({@link #donustur}). Arınma kaldırır.</li>
 *   <li>Azalan yavaşlatma: başta güçlü, süre boyunca sıfıra doğru azalır ({@link #yavaslatAzalan}).</li>
 *   <li>Bastırma: sersemletme gibi kilitler ama sebat kısaltmaz, arınma ({@link #arindir}) kaldırmaz; sadece
 *       bastıran bırakınca ({@link #bastirmaKaldir}) ya da süre bitince kalkar.</li>
 * </ul>
 */
public final class KitleKontrol {
	private static final Identifier HIZ_KILIT = Sampiyonlar.id("kilit_hiz");
	private static final Identifier ZIPLAMA_KILIT = Sampiyonlar.id("kilit_ziplama");
	private static final Identifier YAVASLAMA = Sampiyonlar.id("yavaslama");
	private static final Identifier DONUSUM_HIZ = Sampiyonlar.id("donusum_hiz");
	private static final Identifier DONUSUM_BOY = Sampiyonlar.id("donusum_boy");
	/** Dönüşmüş birimin boyutu (1 = normal). */
	public static final double DONUSUM_BOYUTU = 0.55;

	private static final class Etki {
		int sersem, kok, yavas, sustur, havada, buyu, yanma, korku, bastir, donusum, azalan, azalanToplam;
		double yavasOran, donusumOran, azalanOran;
		Entity buyuKaynak, korkuKaynak;
		ServerPlayer yakan;
		float yanmaHasar;
	}

	private static final Map<LivingEntity, Etki> ETKILER = new HashMap<>();

	/**
	 * Okuma (Ar-Ge 23 A1, {@code stat/EtkiListesi}): birimdeki her etkin kitle kontrolün kalan süresi (tick), türüne göre
	 * (sersem, kok, yavas, sustur, havada, buyu, korku, bastir, donusum, azalan, yanma). Yoksa boş. Davranışa dokunmaz.
	 */
	public static Map<String, Integer> kalanlar(LivingEntity e) {
		Etki k = ETKILER.get(e);
		if (k == null) return Map.of();
		Map<String, Integer> m = new java.util.LinkedHashMap<>();
		int[] d = {k.bastir, k.sersem, k.havada, k.korku, k.buyu, k.donusum, k.sustur, k.kok, k.yavas, k.azalan, k.yanma};
		String[] a = {"bastir", "sersem", "havada", "korku", "buyu", "donusum", "sustur", "kok", "yavas", "azalan", "yanma"};
		for (int i = 0; i < d.length; i++) if (d[i] > 0) m.put(a[i], d[i]);
		return m;
	}

	/** Gösterilen KK türleri (Ar-Ge 23 A5: baş üstü KK çubuğu; etki listesi), öncelik sırasıyla (önce gelen gösterilir). */
	public enum KkTuru { YOK, BASTIRMA, HAVADA, SERSEM, KORKU, BUYU, ALAY, DONUSUM, KOK, SUSTURMA }

	/** @param kalan kalan tick (YOK'ta 0) */
	public record KkDurumu(KkTuru tur, int kalan) {
		public static final KkDurumu YOK = new KkDurumu(KkTuru.YOK, 0);
	}

	/** Salt okuma (Ar-Ge 23 A5): birimdeki en öncelikli kitle kontrol ve kalan süresi; yavaşlatma ve yanma sayılmaz. */
	public static KkDurumu kkDurumu(LivingEntity e) {
		Etki k = ETKILER.get(e);
		if (k != null) {
			if (k.bastir > 0) return new KkDurumu(KkTuru.BASTIRMA, k.bastir);
			if (k.havada > 0) return new KkDurumu(KkTuru.HAVADA, k.havada);
			if (k.sersem > 0) return new KkDurumu(KkTuru.SERSEM, k.sersem);
			if (k.korku > 0) return new KkDurumu(KkTuru.KORKU, k.korku);
			if (k.buyu > 0) return new KkDurumu(KkTuru.BUYU, k.buyu);
		}
		if (Alay.aktif(e)) return new KkDurumu(KkTuru.ALAY, Alay.kalan(e));
		if (k != null) {
			if (k.donusum > 0) return new KkDurumu(KkTuru.DONUSUM, k.donusum);
			if (k.kok > 0) return new KkDurumu(KkTuru.KOK, k.kok);
			if (k.sustur > 0) return new KkDurumu(KkTuru.SUSTURMA, k.sustur);
		}
		return KkDurumu.YOK;
	}

	private KitleKontrol() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
		KilitKonumu.init(); // kilitliyken istemcinin bildirdiği konum sunucuda denetlenir (G4)
		// Sersemlemiş / havadaki / büyülenmiş oyuncu vuramaz
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
				sersemMi(player) || buyuluMu(player) || korkuMu(player) || SihirdarBuyuleri.isinlaniyor(player) || silahsizMi(player) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	private static Etki etki(LivingEntity e) {
		return ETKILER.computeIfAbsent(e, x -> new Etki());
	}

	/**
	 * Sebat (LoL tenacity; {@link com.kuzencraft.sampiyonlar.stat.Statlar#sebat}): sersemletme/kökleme/yavaşlatma/susturma/
	 * büyüleme/korku süresi kısalır. Havaya kaldırma, bastırma ve durağanlık etkilenmez. Yeni bir kitle kontrol türü
	 * eklerken süreyi buradan geçir; yeni sebat kaynağı Statlar'a "sebat"/"sebatB"/"sebatC" olarak yazılır.
	 */
	public static int sebatli(LivingEntity e, int tick) {
		var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(e);
		if (st == null) return tick;
		return (int) Math.round(tick * (1 - st.sebat()));
	}

	/**
	 * Bu hedef kitle kontrole bağışık mı? Bütün kitle kontroller (bu sınıftaki etkiler) ve zorla yer değiştirmeler
	 * ({@link Hareket#cek}, {@link Hareket#it}, {@link Hareket#surukle}, {@link Hareket#zorlaHiz}) uygulanmadan önce
	 * buraya sorar. Kaynaklar: büyü kalkanı ({@link BuyuKalkani}, Kara Melek'in Kara Kalkanı). Yeni bir bağışıklık kaynağı
	 * (ör. "durdurulamaz") buraya eklenir.
	 */
	public static boolean bagisikMi(LivingEntity e) {
		return BuyuKalkani.kkEngeller(e) || Durdurulamaz.aktif(e) || OlumErtele.aktif(e)
				|| com.kuzencraft.sampiyonlar.mac.Izleyiciler.baglamEngeller(e); // maçta kadro dışı oyuncunun yeteneği maçın birimine işlemez // OlumErtele: Parti 14 (Ağıt Hortlağı pasifi)
	}

	/** Hedef bu kitle kontrolü engeller mi? Bağışıklık (salt okunur) veya Gece Kılıcı'nın Bozma kalkanını harcar. */
	public static boolean kkEngellendi(LivingEntity e) {
		return bagisikMi(e) || KaymaKalkani.kkEngeller(e) // Kayma kalkanı (Parti 22): engelleyince harcanır
				|| com.kuzencraft.sampiyonlar.stat.EsyaPasifleriFiziksel.bozmaKk(e);
	}

	/** Uygulanan kitle kontrolü bildirir: rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...) ve eşyalar (Şenlik Borusu). */
	static void kkBildir(LivingEntity e, Entity kaynak, int tick, boolean hareketsiz) {
		com.kuzencraft.sampiyonlar.stat.Runler.kitleKontrol(e, kaynak, tick, hareketsiz);
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriTank.kitleKontrol(e, kaynak, tick);
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.kitleKontrol(e, kaynak, tick, hareketsiz); // Buyruk, Denetim
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDovuscu.kitleKontrol(e, kaynak, tick, hareketsiz); // Sarsılmaz, Ebedî Kış
		// Gündönümü Kızağı: kaynak çoğu çağrıda null gelir (yavaslat/sersemlet...), öbür eşyalar gibi yetenek bağlamından bulunur
		ServerPlayer kp = kaynak instanceof ServerPlayer sp ? sp : com.kuzencraft.sampiyonlar.stat.Runler.baglamdaki();
		if (kp != null) com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDestek.kitleKontrol(e, kp);
	}

	public static void sersemlet(LivingEntity e, int tick) {
		if (!e.isAlive() || kkEngellendi(e) || KkSavma.savustur(e, null)) return;
		tick = sebatli(e, tick);
		Etki k = etki(e);
		k.sersem = Math.max(k.sersem, tick);
		uygula(e, k);
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.sersem"));
		}
		kkBildir(e, null, tick, true); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/** Durağanlık (Kum Saati): sersemletme gibi kilitler ama sebattan etkilenmez ve mesaj göstermez. */
	public static void durgunlastir(LivingEntity e, int tick) {
		if (!e.isAlive()) return;
		Etki k = etki(e);
		k.sersem = Math.max(k.sersem, tick);
		uygula(e, k);
	}

	public static void kokle(LivingEntity e, int tick) {
		if (!e.isAlive() || kkEngellendi(e) || KkSavma.savustur(e, null)) return;
		tick = sebatli(e, tick);
		Etki k = etki(e);
		k.kok = Math.max(k.kok, tick);
		uygula(e, k);
		kkBildir(e, null, tick, true); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/** @param oran 0..1, ör. 0.8 = %80 yavaşlatma */
	public static void yavaslat(LivingEntity e, int tick, double oran) {
		if (!e.isAlive() || kkEngellendi(e)) return;
		tick = sebatli(e, tick);
		var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(e);
		if (st != null) oran *= 1 - Math.min(0.9, st.bonus("yavaslamaDirenci")); // Rüzgâr Çizmeleri
		Etki k = etki(e);
		k.yavas = Math.max(k.yavas, tick);
		k.yavasOran = Math.max(k.yavasOran, oran);
		uygula(e, k);
		kkBildir(e, null, tick, false); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/** Şampiyonun kendi yeteneğinden kaynaklanan yavaşlatma: büyü kalkanı/Bozma harcamaz, sebat/kkBildir tetiklemez. */
	public static void kendiYavaslat(LivingEntity e, int tick, double oran) {
		if (!com.kuzencraft.sampiyonlar.mac.Mac.canliMi(e) || tick <= 0 || oran <= 0) return;
		Etki k = etki(e);
		k.yavas = Math.max(k.yavas, tick);
		k.yavasOran = Math.max(k.yavasOran, Math.min(1, oran));
		uygula(e, k);
	}

	/**
	 * Azalan yavaşlatma (LoL "X% yavaşlatma, N sn içinde azalır"): {@code oran}'dan başlar, süre sonunda 0'a iner.
	 * Normal yavaşlatmalarla birlikteyse güçlü olan geçerlidir.
	 */
	public static void yavaslatAzalan(LivingEntity e, int tick, double oran) {
		if (!e.isAlive() || kkEngellendi(e)) return;
		tick = sebatli(e, tick);
		var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(e);
		if (st != null) oran *= 1 - Math.min(0.9, st.bonus("yavaslamaDirenci"));
		Etki k = etki(e);
		// Şu anki etkin değerden güçlüyse yenisi geçer
		if (oran >= azalanSimdi(k)) {
			k.azalan = tick;
			k.azalanToplam = Math.max(1, tick);
			k.azalanOran = oran;
		}
		uygula(e, k);
		kkBildir(e, null, tick, false); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	private static double azalanSimdi(Etki k) {
		return k.azalan > 0 ? k.azalanOran * k.azalan / k.azalanToplam : 0;
	}

	/** Şu anki toplam yavaşlatma oranı (0..1; normal ve azalan yavaşlatmanın güçlüsü). */
	public static double yavaslamaOrani(LivingEntity e) {
		Etki k = ETKILER.get(e);
		if (k == null) return 0;
		return Math.max(k.yavas > 0 ? k.yavasOran : 0, azalanSimdi(k));
	}

	/**
	 * Dönüştürür (LoL polimorf): hedef küçük zararsız bir hayvancığa döner; yetenek kullanamaz, saldıramaz, hareket hızı
	 * {@code hizAzaltmaLol} (LoL birimi, ör. 60) kadar düşer. Sebat kısaltır, arınma kaldırır.
	 */
	public static void donustur(LivingEntity e, int tick, double hizAzaltmaLol) {
		if (!e.isAlive() || kkEngellendi(e)) return;
		tick = sebatli(e, tick);
		Etki k = etki(e);
		k.donusum = Math.max(k.donusum, tick);
		var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(e);
		double hh = st != null ? st.hareketHizi() : 335; // LoL ortalama şampiyon hızı
		k.donusumOran = Math.min(0.9, hizAzaltmaLol / Math.max(1, hh));
		uygula(e, k);
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.donusum"));
		}
		kkBildir(e, null, tick, false); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	public static boolean donustuMu(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && k.donusum > 0;
	}

	/** Saldıramaz mı (silahsızlanma: dönüşüm)? Sersemletme/büyüleme/korku ayrıca kontrol edilir. */
	public static boolean silahsizMi(LivingEntity e) {
		return donustuMu(e);
	}

	public static void sustur(LivingEntity e, int tick) {
		if (!e.isAlive() || kkEngellendi(e)) return;
		tick = sebatli(e, tick);
		Etki k = etki(e);
		k.sustur = Math.max(k.sustur, tick);
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.sustur"));
		}
		kkBildir(e, null, tick, false); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/**
	 * Havaya kaldırır: yukarı fırlatır ve yere inene kadar (en fazla {@code tick}) sersemlemiş tutar.
	 * @param yukseklik yaklaşık blok (1.0 ≈ 1,2 blok, 1.5 ≈ 2,5 blok)
	 */
	public static void havayaKaldir(LivingEntity e, int tick, double yukseklik) {
		if (!e.isAlive() || kkEngellendi(e) || KkSavma.savustur(e, null)) return;
		Etki k = etki(e);
		k.havada = Math.max(k.havada, tick);
		Hareket.hizVer(e, new Vec3(0, 0.42 * yukseklik + 0.2, 0));
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.havada"));
		}
		kkBildir(e, null, tick, true); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/** Büyüler: hedef {@code kaynak}'a doğru yürür, saldıramaz ve yetenek kullanamaz. */
	public static void buyule(LivingEntity e, Entity kaynak, int tick) {
		if (!e.isAlive() || kkEngellendi(e)) return;
		tick = sebatli(e, tick);
		Etki k = etki(e);
		k.buyu = Math.max(k.buyu, tick);
		k.buyuKaynak = kaynak;
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.buyulendin"));
		}
		kkBildir(e, kaynak, tick, true); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/** Korkutur: hedef {@code kaynak}'tan uzağa kaçar, saldıramaz ve yetenek kullanamaz (LoL korku). */
	public static void korkut(LivingEntity e, Entity kaynak, int tick) {
		if (!e.isAlive() || kkEngellendi(e)) return;
		tick = sebatli(e, tick);
		Etki k = etki(e);
		k.korku = Math.max(k.korku, tick);
		k.korkuKaynak = kaynak;
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.korku"));
		}
		kkBildir(e, kaynak, tick, true); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/**
	 * Bastırır (LoL suppression): hareket edemez, saldıramaz, yetenek kullanamaz. Sebat kısaltmaz, arınma kaldırmaz.
	 * Kanal yeteneği bitince/kesilince bastıran {@link #bastirmaKaldir} çağırır.
	 */
	public static void bastir(LivingEntity e, int tick) {
		if (!e.isAlive() || kkEngellendi(e)) return;
		Etki k = etki(e);
		k.bastir = Math.max(k.bastir, tick);
		uygula(e, k);
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.bastirma"));
		}
		kkBildir(e, null, tick, true); // rünler (Artçı Sarsıntı, Buzul, Yaşam Pınarı...)
	}

	/** Bastırmayı bitirir (kanal kesildi). */
	public static void bastirmaKaldir(LivingEntity e) {
		Etki k = ETKILER.get(e);
		if (k == null) return;
		k.bastir = 0;
		uygula(e, k);
	}

	public static boolean bastirildiMi(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && k.bastir > 0;
	}

	public static boolean korkuMu(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && k.korku > 0;
	}

	/** Yakar: her saniye {@code saniyelikHasar} yetenek hasarı (yakan oyuncu adına). */
	public static void yak(LivingEntity e, ServerPlayer yakan, int tick, float saniyelikHasar) {
		if (!e.isAlive() || com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(yakan, e)) return;
		Etki k = etki(e);
		k.yanma = Math.max(k.yanma, tick);
		k.yakan = yakan;
		k.yanmaHasar = Math.max(k.yanmaHasar, saniyelikHasar);
	}

	public static boolean sersemMi(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && (k.sersem > 0 || k.havada > 0 || k.bastir > 0);
	}

	/**
	 * Ortak kapı: eşya etkini / iksir / totem kullanamaz mı? LoL: sersemletme, havaya kaldırma ve bastırma eşya kullanımını
	 * engeller ({@code mac.Dukkan.kullan}). Hepsi {@link #sersemMi}'de.
	 */
	public static boolean esyaKullanamaz(LivingEntity e) {
		return sersemMi(e);
	}

	/** Hareket edemiyor mu (kökleme dahil; kanalları keser)? */
	public static boolean kokluMu(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && (k.kok > 0 || k.sersem > 0 || k.havada > 0 || k.bastir > 0);
	}

	/**
	 * Hareket kilidi (sersemletme, kökleme, bastırma; havaya kaldırma hariç: yukarı hız serbest) sürüyor mu? Kilit hız
	 * özniteliğiyle uygulanır; oyuncuda konum ayrıca sunucuda denetlenir ({@link KilitKonumu}).
	 */
	public static boolean hareketKilitli(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && (k.sersem > 0 || k.kok > 0 || k.bastir > 0) && k.havada == 0;
	}

	public static boolean havadaMi(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && k.havada > 0;
	}

	public static boolean buyuluMu(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && k.buyu > 0;
	}

	/** Yetenek kullanamaz mı (susturma, büyüleme)? Sersemleme ayrıca {@link #sersemMi} ile kontrol edilir. */
	public static boolean susturulduMu(LivingEntity e) {
		Etki k = ETKILER.get(e);
		return k != null && (k.sustur > 0 || k.buyu > 0 || k.korku > 0 || k.donusum > 0) || Alay.aktif(e);
	}

	private static void tick() {
		Iterator<Map.Entry<LivingEntity, Etki>> it = ETKILER.entrySet().iterator();
		List<Runnable> hasarlar = new ArrayList<>();
		while (it.hasNext()) {
			Map.Entry<LivingEntity, Etki> en = it.next();
			LivingEntity e = en.getKey();
			Etki k = en.getValue();
			if (!com.kuzencraft.sampiyonlar.mac.Mac.canliMi(e)) {
				temizle(e);
				it.remove();
				continue;
			}
			if (k.sersem > 0) k.sersem--;
			if (k.kok > 0) k.kok--;
			if (k.sustur > 0) k.sustur--;
			if (k.yavas > 0 && --k.yavas == 0) k.yavasOran = 0;
			if (k.azalan > 0 && --k.azalan == 0) k.azalanOran = 0;
			if (k.donusum > 0) {
				k.donusum--;
				// Silahsız: yaratık hedefini bırakır (yürümeye devam eder)
				if (e instanceof Mob mob) mob.setTarget(null);
			}
			if (k.havada > 0) {
				k.havada--;
				// İlk birkaç tick'ten sonra yere değdiyse havada olma biter
				if (e.onGround() && e.getDeltaMovement().y <= 0 && k.havada > 0) k.havada = Math.min(k.havada, 1);
			}
			if (k.buyu > 0) {
				k.buyu--;
				Entity kaynak = k.buyuKaynak;
				if (kaynak != null && kaynak.isAlive() && kaynak.level() == e.level()) {
					Vec3 yon = kaynak.position().subtract(e.position());
					if (yon.horizontalDistanceSqr() > 1.5) {
						yon = new Vec3(yon.x, 0, yon.z).normalize().scale(0.13);
						Hareket.hizVer(e, new Vec3(yon.x, Math.min(e.getDeltaMovement().y, 0), yon.z));
					}
				}
				if (e.tickCount % 5 == 0 && e.level() instanceof ServerLevel level) {
					level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 1, 0.2, 0.1, 0.2, 0);
				}
			}
			if (k.bastir > 0) k.bastir--;
			if (k.korku > 0) {
				k.korku--;
				Entity kaynak = k.korkuKaynak;
				if (kaynak != null && kaynak.level() == e.level()) {
					Vec3 yon = e.position().subtract(kaynak.position());
					yon = new Vec3(yon.x, 0, yon.z);
					if (yon.lengthSqr() < 1.0E-4) yon = new Vec3(1, 0, 0);
					yon = yon.normalize().scale(0.13);
					Hareket.hizVer(e, new Vec3(yon.x, Math.min(e.getDeltaMovement().y, 0), yon.z));
				}
			}
			if (k.yanma > 0) {
				k.yanma--;
				if (k.yanma % 20 == 0 && k.yakan != null) {
					ServerPlayer yakan = k.yakan;
					float h = k.yanmaHasar;
					hasarlar.add(() -> AbilityManager.ekHasar(yakan, e, h));
				}
				if (e.tickCount % 4 == 0 && e.level() instanceof ServerLevel level) {
					level.sendParticles(ParticleTypes.FLAME, e.getX(), e.getY(0.5), e.getZ(), 2, 0.25, 0.4, 0.25, 0.01);
				}
				if (k.yanma == 0) k.yanmaHasar = 0;
			}

			boolean kontrolsuz = k.sersem > 0 || k.havada > 0 || k.buyu > 0 || k.korku > 0 || k.bastir > 0;
			if (kontrolsuz && e instanceof Mob mob) {
				mob.setTarget(null);
				mob.getNavigation().stop();
			}
			if ((k.sersem > 0 || k.havada > 0 || k.bastir > 0) && e.tickCount % 4 == 0 && e.level() instanceof ServerLevel level) {
				double a = e.tickCount * 0.6;
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX() + Math.cos(a) * 0.4, e.getY() + e.getBbHeight() + 0.25,
						e.getZ() + Math.sin(a) * 0.4, 1, 0, 0, 0, 0);
			}
			if (k.sustur > 0 && e.tickCount % 10 == 0 && e.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.NOTE, e.getX(), e.getY() + e.getBbHeight() + 0.4, e.getZ(), 1, 0, 0, 0, 0);
			}

			if (k.sersem == 0 && k.kok == 0 && k.yavas == 0 && k.sustur == 0 && k.havada == 0 && k.buyu == 0 && k.yanma == 0 && k.korku == 0 && k.bastir == 0
					&& k.donusum == 0 && k.azalan == 0) {
				temizle(e);
				it.remove();
			} else {
				uygula(e, k);
			}
		}
		// Yanma hasarı döngü bittikten sonra (hasar olayları haritayı değiştirebilir)
		hasarlar.forEach(Runnable::run);
	}

	private static void uygula(LivingEntity e, Etki k) {
		// Havaya kalkan hedefin yukarı hızını bozmamak için hareket kilidi havadayken uygulanmaz
		boolean kilitli = (k.sersem > 0 || k.kok > 0 || k.bastir > 0) && k.havada == 0;
		ayarla(e, Attributes.MOVEMENT_SPEED, HIZ_KILIT, kilitli ? -1.0 : 0);
		ayarla(e, Attributes.JUMP_STRENGTH, ZIPLAMA_KILIT, kilitli || k.havada > 0 ? -1.0 : 0);
		ayarla(e, Attributes.MOVEMENT_SPEED, YAVASLAMA, -Math.max(k.yavas > 0 ? k.yavasOran : 0, azalanSimdi(k)));
		ayarla(e, Attributes.MOVEMENT_SPEED, DONUSUM_HIZ, k.donusum > 0 ? -k.donusumOran : 0);
		ayarla(e, Attributes.SCALE, DONUSUM_BOY, k.donusum > 0 ? DONUSUM_BOYUTU - 1 : 0);
		// Zorla yer değiştirme (kanca çekişi, atılma) sersemletmeye üstün gelir
		if (kilitli && !Hareket.atiliyorMu(e)) {
			Vec3 v = e.getDeltaMovement();
			e.setDeltaMovement(0, Math.min(v.y, 0), 0);
		}
	}

	private static void ayarla(LivingEntity e, Holder<Attribute> attr, Identifier id, double miktar) {
		AttributeInstance inst = e.getAttribute(attr);
		if (inst == null) return;
		AttributeModifier eski = inst.getModifier(id);
		if (miktar == 0) {
			if (eski != null) inst.removeModifier(id);
			return;
		}
		if (eski != null && Math.abs(eski.amount() - miktar) < 1.0E-4) return;
		if (eski != null) inst.removeModifier(id);
		inst.addTransientModifier(new AttributeModifier(id, miktar, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	/** Sadece yavaşlatmaları kaldırır (Dağlı gibi). */
	public static void yavaslamaKaldir(LivingEntity e) {
		Etki k = ETKILER.get(e);
		if (k == null) return;
		k.yavas = 0;
		k.yavasOran = 0;
		k.azalan = 0;
		k.azalanOran = 0;
		uygula(e, k);
	}

	/** Tüm kitle kontrollerini kaldırır (arınma; durdurulamaz atılmalar). Yanma ve bastırma kalır. */
	public static void arindir(LivingEntity e) {
		Etki k = ETKILER.get(e);
		if (k == null) {
			Alay.kaldir(e);
			return;
		}
		k.sersem = k.kok = k.yavas = k.sustur = k.havada = k.buyu = k.korku = k.donusum = k.azalan = 0;
		Alay.kaldir(e);
		temizle(e);
		if (k.bastir > 0) uygula(e, k);
	}

	/** Ölüm / izleyici geçişi: yanma ve bastırma dahil bütün kitle kontrol etkilerini temizler. */
	public static void olumTemizle(LivingEntity e) {
		ETKILER.remove(e);
		Alay.kaldir(e);
		temizle(e);
	}

	private static void temizle(LivingEntity e) {
		ayarla(e, Attributes.MOVEMENT_SPEED, HIZ_KILIT, 0);
		ayarla(e, Attributes.JUMP_STRENGTH, ZIPLAMA_KILIT, 0);
		ayarla(e, Attributes.MOVEMENT_SPEED, YAVASLAMA, 0);
		ayarla(e, Attributes.MOVEMENT_SPEED, DONUSUM_HIZ, 0);
		ayarla(e, Attributes.SCALE, DONUSUM_BOY, 0);
	}

	// --- Hedef seçimi ----------------------------------------------------------------------

	/**
	 * Yeteneklerin vurabileceği bir hedef mi? Kendin, takım arkadaşların (scoreboard takımı) ve onların evcil
	 * hayvanları, kendi evcil hayvanların, zırh askıları, izleyiciler ve yaratıcı moddakiler hariç.
	 */
	public static boolean dusmanMi(ServerPlayer oyuncu, LivingEntity e) {
		if (e == oyuncu || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand || e instanceof Yapi || Dokunulmazlik.aktif(e)) return false;
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(oyuncu, e)) return false; // maçta kadro dışı ↔ maçın birimleri
		if (com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.hedefDisi(e)) return false; // maçta Vadi'deki vanilya / mod yaratığı
		if (e instanceof TamableAnimal t && t.isOwnedBy(oyuncu)) return false;
		if (e instanceof Player p && p.isCreative()) return false;
		if (oyuncu.isAlliedTo(e)) return false;
		return true;
	}

	/** Destek yeteneklerinin (iyileştirme, kalkan) etkileyebileceği bir dost mu? Kendin dahil. */
	public static boolean dostMu(ServerPlayer oyuncu, LivingEntity e) {
		if (!e.isAlive() || e.isSpectator()) return false;
		if (e == oyuncu) return true;
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(oyuncu, e)) return false; // eski takımı kalmış kadro dışı oyuncu dost değil
		// LoL: iyileştirme/kalkan şampiyonlara gider, dost minyonlara değil
		if (e instanceof LolBirimi && !(e instanceof Kukla)) return false; // kukla şampiyon yerine geçer
		if (com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.hedefDisi(e)) return false;
		if (e instanceof TamableAnimal t && t.isOwnedBy(oyuncu)) return true;
		return oyuncu.getTeam() != null && oyuncu.isAlliedTo(e);
	}

	/** Sunucudaki tüm takım arkadaşı oyuncular (kendin dahil; takımsızsan sadece sen). Küresel destek ultileri için. */
	public static List<ServerPlayer> takimArkadaslari(ServerPlayer oyuncu) {
		List<ServerPlayer> sonuc = new ArrayList<>();
		for (ServerPlayer p : oyuncu.level().getServer().getPlayerList().getPlayers()) {
			if (p.level() == oyuncu.level() && dostMu(oyuncu, p)) sonuc.add(p);
		}
		return sonuc;
	}

	/** Bir noktanın etrafındaki (yatay yarıçap, dikey ±yükseklik) düşmanlar. */
	public static List<LivingEntity> alandakiDusmanlar(ServerPlayer oyuncu, Vec3 merkez, double yaricap, double yukseklik) {
		return alandakiler(oyuncu, merkez, yaricap, yukseklik, true);
	}

	/** Bir noktanın etrafındaki dostlar (kendin dahil). */
	public static List<LivingEntity> alandakiDostlar(ServerPlayer oyuncu, Vec3 merkez, double yaricap, double yukseklik) {
		return alandakiler(oyuncu, merkez, yaricap, yukseklik, false);
	}

	private static List<LivingEntity> alandakiler(ServerPlayer oyuncu, Vec3 merkez, double yaricap, double yukseklik, boolean dusman) {
		AABB kutu = new AABB(merkez.x - yaricap, merkez.y - yukseklik, merkez.z - yaricap,
				merkez.x + yaricap, merkez.y + yukseklik, merkez.z + yaricap);
		List<LivingEntity> sonuc = new ArrayList<>();
		for (LivingEntity e : oyuncu.level().getEntitiesOfClass(LivingEntity.class, kutu,
				x -> dusman ? dusmanMi(oyuncu, x) : dostMu(oyuncu, x))) {
			double dx = e.getX() - merkez.x, dz = e.getZ() - merkez.z;
			if (dx * dx + dz * dz <= yaricap * yaricap) sonuc.add(e);
		}
		return sonuc;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün birimlerdeki kitle kontrolleri, yavaşlatmalar ve yanmalar (öznitelikleriyle) kalkar. */
	public static void hepsiniTemizle() {
		for (LivingEntity e : new ArrayList<>(ETKILER.keySet())) temizle(e);
		ETKILER.clear();
		Alay.hepsiniTemizle();
		Durdurulamaz.hepsiniTemizle();
		KilitKonumu.temizle();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("KitleKontrol", KitleKontrol::hepsiniTemizle); } // sıfırlama defteri: + Alay, Durdurulamaz, KilitKonumu
}
