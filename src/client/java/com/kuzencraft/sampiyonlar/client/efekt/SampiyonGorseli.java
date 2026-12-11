package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.client.EfektDurumu;
import com.kuzencraft.sampiyonlar.client.Gorus;
import com.kuzencraft.sampiyonlar.client.TakimRengi;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Şampiyon can çubukları (LoL gibi başın üstünde): takım arkadaşları mavi, rakipler kırmızı. Rakip sadece görülebiliyorsa
 * ({@link Gorus}) çizilir; duvar arkasındaki rakibin çubuğu yoktur. Her 100 canda bir ince çentik (LoL'deki gibi).
 * Altında kaynak çubuğu (mana / enerji / akış / pasif yük), solunda seviye kutusu (LoL; Ar-Ge 16 G2): değerler sunucudan
 * ({@code champion/CubukBilgisi}), sisteki rakibinki hiç gelmez. Vurgu şeridi ve "lakap / ad" etiketi: {@link SampiyonTanima}.
 */
final class SampiyonGorseli {
	private static final double MENZIL = 40;
	private static final float UZUN = 1.3F, KALIN = 0.13F;

	private SampiyonGorseli() {}

	static void ciz(Ciz c) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		SampiyonTanima.kareBasi();
		for (Player p : mc.level.players()) {
			if (p == mc.player || !p.isAlive() || p.isSpectator() || EfektDurumu.gizli(p) || !Gorus.gorunur(p)) continue;
			Vec3 konum = p.getPosition(c.kesir);
			double mesafe = konum.distanceTo(c.kamera);
			if (mesafe > MENZIL) continue;
			float oran = Math.max(0, Math.min(1, p.getHealth() / Math.max(1, p.getMaxHealth())));
			// Uzakta büyür (SampiyonTanima.olcek): dünya boyunda 18 blokta çubuk ve etiket okunmuyordu
			float o = SampiyonTanima.olcek(mesafe);
			// Başın biraz üstünde (büyüyünce alt yarısı ve vurgu şeridi başa girmesin)
			Vec3 tepe = CanCubugu.yer(c, p, konum, 0.12 + 0.12 * (o - 1));
			boolean dost = p.getTeam() != null && p.getTeam() == mc.player.getTeam()
					|| p.getTeam() != null && TakimRengi.dost(p.getTeam().getName());
			int takim = dost ? CanCubugu.DOST : CanCubugu.RAKIP;
			// Çentikler: her 100 can (oyuncu canı zaten LoL ölçeğinde)
			// Altında kaynak çubuğu (stat/KaynakCubugu: alt paneldekiyle aynı tür; yoksa çubuk yok), solunda seviye kutusu:
			// sunucudan, yalnız görülen şampiyon
			var bilgi = CanCubugu.bilgi(p);
			var tur = CanCubugu.kaynakTuru(bilgi);
			boolean kaynakVar = tur.cubuk();
			// Ar-Ge 23 A5/A6: eriyen iz, kalkanlar, infaz çizgisi, Ağır Yara, altta KK çubuğu (stat/BirimGorunumu)
			CanCubugu.birimCiz(c, p, tepe, UZUN * o, KALIN * o, oran, CanCubugu.cubukRengi(p, takim), (int) (p.getMaxHealth() / 100), kaynakVar);
			if (kaynakVar) {
				CanCubugu.kaynakCiz(c, tepe, UZUN * o, KALIN * o, bilgi.kaynak() / (float) bilgi.maks(), tur.dunya,
						tur.parlar(bilgi.kaynak(), bilgi.maks()));
			}
			// Şampiyonu tanıma: solda seviye kutusu (takım renginde çerçeve), altta vurgu şeridi, üstte "lakap / ad"
			SampiyonTanima.ciz(c, p, tepe, UZUN * o, KALIN * o, o, takim, dost, bilgi == null ? 0 : bilgi.seviye(), kaynakVar);
		}
		SampiyonTanima.etiketleriCiz(c);
	}
}
