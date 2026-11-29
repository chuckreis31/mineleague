package com.kuzencraft.sampiyonlar.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * İstemci tarafı görüş (fog of war'un ilk adımı): bir şampiyonun adı ve can çubuğu sadece görülebiliyorsa çizilir.
 * Takım arkadaşları her zaman görünür; rakip, aradaki bloklar görüşü kesiyorsa (duvar arkası) gizlenir.
 * Sonuç her oyun tick'inde bir kez hesaplanır (çizim karesi başına ışın atmamak için).
 */
public final class Gorus {
	private Gorus() {}

	private static final Map<Integer, Boolean> ONBELLEK = new HashMap<>();
	/** Sunucunun savaş sisi: takımımın göremediği varlıklar (çizilmez). */
	private static volatile java.util.Set<Integer> SIS = java.util.Set.of();

	public static void sisGeldi(com.kuzencraft.sampiyonlar.network.SisPayload p) {
		SIS = new java.util.HashSet<>(p.gizli());
	}

	public static void sisTemizle() {
		SIS = java.util.Set.of();
	}

	/** Bağlantı kesilince / yeni dünyada ({@link IstemciDurumu}): sis ve görüş hattı önbelleği. */
	public static void sifirla() {
		sisTemizle();
		ONBELLEK.clear();
		onbellekTick = -1;
		sahaTick = -1;
		sahaYakin = false;
	}

	/** Bu varlık savaş sisinde mi (takımım görmüyor)? Sisteki varlık, can çubuğu ve adı dahil hiç çizilmez. */
	public static boolean sisde(Entity e) {
		return !SIS.isEmpty() && e != Minecraft.getInstance().player && SIS.contains(e.getId());
	}

	/** Testler için: sisteki varlık sayısı. */
	public static int sisSayisi() {
		return SIS.size();
	}

	/** Testler için: bu kimlik sunucunun son sis listesinde mi? */
	public static boolean sisListesinde(int id) {
		return SIS.contains(id);
	}
	private static long onbellekTick = -1;

	/**
	 * Süren maç bu oyuncuyu ilgilendiriyor mu: katılımcıyım ya da Vadi boyutundayım (izleyici). Sunucu {@code MacPayload}'ı
	 * herkese yollar; maç sürerken üst dünyada hayatta kalma oynayan oyuncuda maç kuralları (ad etiketi gizleme, kırmızı
	 * boyama, çalı yaklaştırma, Tab tablosu, maç şeridi) devreye girmesin (Ar-Ge 9 U5). Harita elle ana dünyaya
	 * işaretlendiyse (istemci haritanın yerini bilmez) ölçü, çevrede yüklü bir maç yapısı ya da minyon olmasıdır: sahayı
	 * izleyen takımsız oyuncu ilgili, aynı dünyanın uzağındaki oyuncu ilgisiz.
	 */
	public static boolean macBenim() {
		if (EsyaHud.durum.mac() || MacHud.durum.takim() >= 0) return true;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return false;
		// Vadi alanında (Vadi boyutu ya da yerleştirilmiş Vadi: sunucunun alan paketi) maç beni ilgilendirir
		if (com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.ayriBoyut(mc.level)
				|| mc.player != null && com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.icinde(mc.player)) return true;
		long simdi = mc.level.getGameTime();
		if (simdi != sahaTick) {
			sahaTick = simdi;
			sahaYakin = false;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof com.kuzencraft.sampiyonlar.mac.MacYapisi || e instanceof com.kuzencraft.sampiyonlar.mac.Minyon) {
					sahaYakin = true;
					break;
				}
			}
		}
		return sahaYakin;
	}

	/** {@link #macBenim}: bu tick'te çevrede maç yapısı / minyon var mı (tick başına bir tarama). */
	private static long sahaTick = -1;
	private static boolean sahaYakin;

	/**
	 * Maçın izleyicisiyim: maç kurulu, kadroda değilim (sunucu takımımı -1 yollar) ve maçın dünyasındayım. Yetenek çubuğu,
	 * eşya yuvaları, dükkân ve mod tuşları kapalı; maç şeridi, Tab tablosu, minimap ve maç sonu ekranı açık (mac.Izleyiciler).
	 */
	public static boolean izleyici() {
		return MacHud.durum.asama() != 0 && MacHud.durum.takim() < 0 && !EsyaHud.durum.mac() && macBenim();
	}

	/** Maçın bir aşaması (seçim, oyun, bitiş) sürüyor ve beni ilgilendiriyor: maç HUD'u, Tab tablosu, birim çubukları. */
	public static boolean macEkrani() {
		return MacHud.durum.asama() != 0 && macBenim();
	}

	/** Maçta mıyız (görüş kuralları sadece maçta, maçla ilgili oyuncuda geçerli). */
	public static boolean macta() {
		return (EsyaHud.durum.mac() || MacHud.durum.asama() == 2) && macBenim();
	}

	/** Bu oyuncunun adı / can çubuğu bana gösterilsin mi? */
	public static boolean gorunur(Player p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || p == mc.player) return true;
		if (!macta()) return true;
		if (sisde(p)) return false;
		if (p.getTeam() != null && p.getTeam() == mc.player.getTeam()) return true;
		long simdi = mc.level.getGameTime();
		if (simdi != onbellekTick) {
			ONBELLEK.clear();
			onbellekTick = simdi;
		}
		return ONBELLEK.computeIfAbsent(p.getId(), id -> gorusHatti(mc.player, p));
	}

	/** Gözümden onun başına, gövdesine ya da ayağına blok engeli olmadan ulaşılıyor mu? */
	private static boolean gorusHatti(Player ben, Entity o) {
		Vec3 goz = ben.getEyePosition();
		if (goz.distanceToSqr(o.position()) > 128 * 128) return false;
		double[] yukseklik = {o.getBbHeight() * 0.9, o.getBbHeight() * 0.5, 0.15};
		for (double h : yukseklik) {
			Vec3 hedef = o.position().add(0, h, 0);
			if (!com.kuzencraft.sampiyonlar.mac.Sis.duvarEngeli(DuvarOnizleme.gercekBloklar(ben.level()), goz, hedef)) return true; // önizleme camı değil asıl duvar
		}
		return false;
	}
}
