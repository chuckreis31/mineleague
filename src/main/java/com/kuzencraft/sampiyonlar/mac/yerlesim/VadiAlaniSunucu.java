package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.VadiAlaniPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

/**
 * Vadi alanının sunucu işleri (Ar-Ge 13, aşama A):
 * <ul>
 *   <li><b>Alan paketi</b> ({@link VadiAlaniPayload}): girişte, yerleşim değişince ({@link #degisti}) ve iki saniyede bir
 *       yalnız değiştiyse ({@link DegisinceGonder}) her oyuncuya; istemci {@code VadiAlani.istemciAyarla}.</li>
 *   <li><b>Mob kuralı</b> (gerçek dünyaya yerleştirilmiş Vadi): alanda doğal doğma kapalı ({@code VadiDogmaMixin}: biyom
 *       doğmaları, modların biyoma eklediği moblar da); alanda yüklenen / doğan düşman mob (özel doğurucular: fantom, devriye,
 *       modların kendi doğurucuları ve olayları) kaldırılır; maç kuruluyken alana dışarıdan giren düşman moblar da kaldırılır.
 *       Düşman = {@link Enemy} uygulayan her mob, <b>ad alanından bağımsız</b> (Vadi kalkanı, Ar-Ge 14 §5; eskiden yalnız
 *       vanilya): yalnız {@code sampiyonlar} türleri (maçın kendi birimleri ve canavarları) hariç. Ayrı Vadi boyutunda
 *       vanilya yaratıkları {@link VadiBoyutu} kaldırır (eski kural), modlu düşman mobları da burası.
 *       <b>Gerçek dünyada adlandırılmış / kalıcı / sahipli düşman</b> (başka modun patronu, ad etiketli yaratık) silinmez,
 *       alanın dışına taşınır ({@link AlanVarliklari#korunur}, {@link AlanVarliklari#dene}; Fable 2 F16).</li>
 *   <li><b>Yaratık kuralı</b> (Ar-Ge 18 F; {@code Enemy} olmayanlar da: iskelet at, hayvan, golem, modların pasif mobları).
 *       <b>Her zaman:</b> alana yeni yaratık doğmaz ({@link #yeniEklenen}: doğurucu, olay, yıldırım, komut), dönüşüm olmaz
 *       ({@link #donusemez}), iskelet tuzağı açılmaz ({@link #tuzakAcilamaz}). <b>Maç kuruluyken:</b> alandakiler
 *       {@link AlanVarliklari#islem} ile dışarı taşınır / silinir (her saniye), o ana kadar da hedef değildir
 *       ({@link #hedefDisi}). Maç yokken alanda duran hayvana / bineğe dokunulmaz.</li>
 * </ul>
 */
public final class VadiAlaniSunucu {
	private VadiAlaniSunucu() {}

	private static final DegisinceGonder GONDER = new DegisinceGonder();
	/** Bir sonraki tick'te kaldırılacak moblar (yükleme olayının içinde kaldırmak varlık yöneticisini bozabilir). */
	private static final List<Entity> KALDIRILACAK = new ArrayList<>();
	/** Alanın dışına taşınacak yaratıklar (kimliğe göre; F16, Ar-Ge 18 F). */
	private static final java.util.Map<java.util.UUID, AlanVarliklari.Tasinan> TASINACAK = new java.util.LinkedHashMap<>();
	/** Testler için: alandan kaldırılan (doğması engellenen dahil) / dışarı taşınan yabancı yaratık sayısı. */
	public static int kaldirilanMob, tasinanMob;

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, gonderici, server) -> {
			ServerPlayer p = handler.getPlayer();
			if (p instanceof FakePlayer || !ServerPlayNetworking.canSend(p, VadiAlaniPayload.TYPE)) return;
			VadiAlaniPayload paket = paket(server);
			GONDER.gerekli(p, paket, server.getTickCount());
			gonderici.sendPacket(paket);
		});
		com.kuzencraft.sampiyonlar.champion.OyuncuCikisi.dinle("vadi alanı", GONDER::unut);
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (yabanciDusman(e, level)) KALDIRILACAK.add(e);
		});
		ServerTickEvents.END_SERVER_TICK.register(VadiAlaniSunucu::tick);
	}

	/** Etkin alanın paketi. */
	public static VadiAlaniPayload paket(MinecraftServer server) {
		return VadiAlaniPayload.of(VadiAlani.sunucuYerlesimi(server));
	}

	/** Yerleşim değişti ({@code VadiNoktalari.kaydet}): herkese hemen gönder. */
	public static void degisti(MinecraftServer server) {
		if (server == null || !server.isSameThread()) return;
		VadiAlaniPayload paket = paket(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer || !ServerPlayNetworking.canSend(p, VadiAlaniPayload.TYPE)) continue;
			GONDER.gerekli(p, paket, server.getTickCount());
			ServerPlayNetworking.send(p, paket);
		}
	}

	private static void tick(MinecraftServer server) {
		if (!KALDIRILACAK.isEmpty()) {
			// Kopya: taşıma hedef parçayı yüklerken yeni yükleme olayları listeye ekleyebilir
			List<Entity> l = List.copyOf(KALDIRILACAK);
			KALDIRILACAK.clear();
			for (Entity e : l) uzaklastir(e);
		}
		tasimalar();
		int simdi = server.getTickCount();
		if (simdi % 20 != 7) return;
		VadiAlaniPayload paket = paket(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer || !ServerPlayNetworking.canSend(p, VadiAlaniPayload.TYPE)) continue;
			if (GONDER.gerekli(p, paket, simdi)) ServerPlayNetworking.send(p, paket);
		}
		// Maç kuruluyken alanda kalan / alana giren yabancı yaratıklar (ad alanından bağımsız). Ayrı boyutta taşınacak yer yok:
		// yalnız modlu düşman kaldırılır, vanilyayı VadiBoyutu zaten temizler
		if (Mac.asama() == Mac.Asama.BEKLEME) return;
		VadiYerlesimi y = VadiAlani.sunucuYerlesimi(server);
		if (y == null) return;
		for (ServerLevel level : server.getAllLevels()) {
			AABB kutu = VadiAlani.alanKutusu(level);
			if (kutu == null) continue;
			boolean ayri = VadiAlani.ayriBoyut(level);
			for (Mob m : level.getEntitiesOfClass(Mob.class, kutu, m -> ayri ? yabanciDusmanTuru(m) && !VadiBoyutu.vanillaYaratik(m)
					: yabanciYaratik(m) && VadiAlani.icinde(m))) uzaklastir(m);
		}
	}

	/**
	 * Vadi'ye ait olmayan düşman mob türü mü? {@link Enemy} uygulayan her {@link Mob} (vanilya ya da başka mod), modun kendi
	 * türleri ({@code sampiyonlar:*}: minyon, canavar, kukla...) hariç.
	 */
	public static boolean yabanciDusmanTuru(Entity e) {
		return e instanceof Enemy && yabanciYaratik(e);
	}

	/** Vadi'ye ait olmayan yaratık mı: vanilyanın ya da başka bir modun her {@link Mob}'u (düşman olsun olmasın). */
	public static boolean yabanciYaratik(Entity e) {
		return e instanceof Mob
				&& !Sampiyonlar.MOD_ID.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace());
	}

	/** Maç kuruluyken Vadi alanındaki yabancı yaratık: yetenek, normal vuruş ve destek hedefi olamaz. */
	public static boolean hedefDisi(Entity e) {
		return Mac.asama() != Mac.Asama.BEKLEME && yabanciYaratik(e) && VadiAlani.icinde(e);
	}

	/** Doğma kuralı burada işler mi: Vadi alanındaki yabancı yaratık (maç olsun olmasın). */
	private static boolean dogmaKurali(Entity e) {
		return yabanciYaratik(e) && VadiAlani.icinde(e) && !(VadiBoyutu.temizlikKapali && VadiAlani.ayriBoyut(e.level()));
	}

	/**
	 * Dünyaya yeni eklenen varlık ({@code ServerLevel.addFreshEntity}; kayıttan yükleme, omuzdan inme ve boyut değiştirme
	 * buradan geçmez). Korunmayan yabancı yaratık alanda doğmaz. Korunan ({@link AlanVarliklari#korunur}) silinmez: kimsenin
	 * olmayanı (gezgin tüccar, kalıcı doğan olay yaratığı) alanın dışına taşınır, birinin olanına dokunulmaz.
	 *
	 * @return true: eklenmesin
	 */
	public static boolean yeniEklenen(Entity e) {
		if (e.isRemoved() || !dogmaKurali(e)) return false;
		if (!AlanVarliklari.korunur(e)) {
			kaldir(e);
			return true;
		}
		if (!VadiAlani.ayriBoyut(e.level()) && !AlanVarliklari.birinin(e) && AlanVarliklari.islem(e) == AlanVarliklari.Islem.TASI) disariTasi(e);
		return false;
	}

	/**
	 * Alanda dönüşüm yok (yıldırımla domuz/köylü, boğulma, bölünme...). Yalnız yenisinin eklenmesi engellenseydi vanilya
	 * eskisini yine silerdi; bu yüzden dönüşümden önce sorulur.
	 */
	public static boolean donusemez(Mob m) {
		return !m.level().isClientSide() && dogmaKurali(m);
	}

	/**
	 * Alandaki iskelet tuzağı açılmaz (kayıttan gelen eski tuzak; yenisi zaten doğmaz): açılınca doğan binici ve atlar
	 * kalıcı + evcil olduğundan korunan sayılır, silinemezdi.
	 *
	 * @return true: açılmasın
	 */
	public static boolean tuzakAcilamaz(SkeletonHorse at) {
		if (!dogmaKurali(at)) return false;
		at.setTrap(false);
		if (!AlanVarliklari.korunur(at)) kaldir(at);
		return true;
	}

	/** Vadi alanında yüklenen / doğan yabancı düşman mob mu? (Ayrı boyutta vanilyayı {@link VadiBoyutu} kaldırır.) */
	private static boolean yabanciDusman(Entity e, ServerLevel level) {
		if (!yabanciDusmanTuru(e)) return false;
		if (VadiAlani.ayriBoyut(level)) return !VadiBoyutu.vanillaYaratik(e) && !VadiBoyutu.temizlikKapali;
		return VadiAlani.yatayIcinde(level, e.getX(), e.getZ());
	}

	/**
	 * Alandaki yabancı yaratık: gerçek dünyaya yerleştirilmiş Vadi'de {@link AlanVarliklari#islem} (taşınacak olan yer
	 * bulunamazsa da silinmez, yerinde kalır). Ayrı Vadi boyutunda hep kaldırılır.
	 */
	private static void uzaklastir(Entity e) {
		if (e.isRemoved()) return;
		if (VadiAlani.ayriBoyut(e.level())) {
			kaldir(e);
			return;
		}
		switch (AlanVarliklari.islem(e)) {
			case SIL -> kaldir(e);
			case TASI -> disariTasi(e);
			case YEDEKLE, DOKUNMA -> {} // korunan su canlısı: karada yaşamaz, burada yedek de yok; hedef dışı olarak kalır
		}
	}

	private static void disariTasi(Entity e) {
		if (VadiAlani.yerlesim(e.level()) != null) TASINACAK.computeIfAbsent(e.getUUID(), k -> new AlanVarliklari.Tasinan(e));
	}

	/**
	 * Dışarı taşınacak yaratıklar: hedef parçası (varlıklarıyla) süreli biletle yüklenince taşınır; 30 sn içinde
	 * olmazsa yerinde bırakılır (silinmez).
	 */
	private static void tasimalar() {
		if (TASINACAK.isEmpty()) return;
		var it = TASINACAK.values().iterator();
		while (it.hasNext()) {
			AlanVarliklari.Tasinan t = it.next();
			if (!(t.e.level() instanceof ServerLevel l) || VadiAlani.yerlesim(l) == null) {
				it.remove();
				continue;
			}
			var sonuc = AlanVarliklari.dene(l, VadiAlani.yerlesim(l), t,
					(cx, cz) -> l.getChunkSource().addTicketWithRadius(Insaci.TASIMA_BILETI, new net.minecraft.world.level.ChunkPos(cx, cz), AlanVarliklari.BILET_YARICAPI));
			if (sonuc == AlanVarliklari.Sonuc.TASINDI) tasinanMob++;
			if (sonuc != AlanVarliklari.Sonuc.BEKLE) it.remove();
			else if (t.bekleme > 20 * 30) {
				Sampiyonlar.LOGGER.warn("Vadi alanı: {} dışarı taşınamadı (hedef parça yüklenmedi), yerinde bırakıldı", t.e.getType());
				it.remove();
			}
		}
	}

	private static void kaldir(Entity e) {
		if (e.isRemoved()) return;
		e.ejectPassengers();
		e.discard();
		kaldirilanMob++;
		Sampiyonlar.LOGGER.debug("Vadi alanı: yabancı yaratık kaldırıldı ({})", e.getType());
	}

	static {
		MacDurumu.sunucuDurunca("VadiAlaniSunucu", () -> {
			GONDER.temizle();
			KALDIRILACAK.clear();
			TASINACAK.clear();
		});
		MacDurumu.kanca("VadiAlaniSunucu.kaldirilanMob", () -> kaldirilanMob = 0);
		MacDurumu.kanca("VadiAlaniSunucu.tasinanMob", () -> tasinanMob = 0);
	}
}
