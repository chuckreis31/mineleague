package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Maçta minimap verisi: her takıma kendi birimleri (totemleri dahil) ve savaş sisinin ({@link Sis}) gösterdiği düşmanlar
 * (görülen rakip totemler dahil). Yapılar (kule, inhibitör, nexus) her iki takıma da her zaman görünür (LoL'de de öyle).
 */
public final class Minimap {
	private Minimap() {}

	public static void gonder(MinecraftServer server) {
		List<ServerPlayer> oyuncular = Mac.katilimcilar(server);
		if (oyuncular.isEmpty()) return;
		VadiNoktalari vn = VadiNoktalari.get(server);
		byte doku = VadiUretici.KIMLIK.equals(vn.uretici) ? MinimapPayload.DOKU_URETILEN
				: vn.vadiMi() ? MinimapPayload.DOKU_INDIRILEN : MinimapPayload.DOKU_YOK;
		String harita = HaritaTanimi.varsayilanSecili() ? "" : String.valueOf(HaritaTanimi.hazir().kimlik());
		List<Birim> herkes = new ArrayList<>();
		List<LivingEntity> varliklar = new ArrayList<>();
		MinimapPayload[] takimPaketi = new MinimapPayload[2];
		for (ServerPlayer p : oyuncular) {
			String t = Takimlar.takimi(p);
			if (t == null) continue;
			PlayerState s = AbilityManager.asilDurum(p); // ödünç kit sürse de kendi şampiyonu ve ultisi
			boolean olu = Mac.oluMu(p);
			short ulti;
			if (olu) ulti = -3;
			else if (s == null || s.statlar == null) ulti = -1;
			else if (s.statlar.derece[3] == 0) ulti = -2;
			else ulti = (short) ((s.sayaclar[3] + 19) / 20);
			herkes.add(new Birim(MinimapPayload.SAMPIYON, takim(t), p.getId(), (float) p.getX(), (float) p.getZ(),
					s == null ? "" : s.sampiyon.id(), yuzde(p), ulti, Roller.rol(p), Mac.dogmaSaniye(p)));
			varliklar.add(olu ? null : p);
		}
		for (Minyon m : Minyonlar.canli()) {
			if (!m.isAlive()) continue;
			herkes.add(new Birim(MinimapPayload.MINYON, takim(m.takim()), m.getId(), (float) m.getX(), (float) m.getZ(), "", yuzde(m), (short) -1, ""));
			varliklar.add(m);
		}
		for (Totem t : Totemler.canli()) {
			if (!t.isAlive() || t.takim() == null) continue;
			herkes.add(new Birim(MinimapPayload.TOTEM, takim(t.takim()), t.getId(), (float) t.getX(), (float) t.getZ(),
					t.uzak() ? "uzak" : t.kontrol() ? "kontrol" : "gizli", yuzde(t), (short) -1, ""));
			varliklar.add(t);
		}
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!y.isAlive()) continue;
			byte tur = switch (y.tur()) {
				case INHIBITOR -> MinimapPayload.INHIBITOR;
				default -> MinimapPayload.KULE;
			};
			herkes.add(new Birim(tur, takim(y.takim()), y.getId(), (float) y.getX(), (float) y.getZ(), "", yuzde(y), (short) -1, ""));
			varliklar.add(y);
		}
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			Nexus x = Mac.nexus(t);
			if (x != null && x.isAlive()) {
				herkes.add(new Birim(MinimapPayload.NEXUS, takim(t), x.getId(), (float) x.getX(), (float) x.getZ(), "", yuzde(x), (short) -1, ""));
				varliklar.add(x);
			}
		}

		for (byte takim = 0; takim < 2; takim++) {
			List<Birim> l = new ArrayList<>();
			for (int i = 0; i < herkes.size(); i++) {
				Birim b = herkes.get(i);
				boolean yapi = MinimapPayload.yapi(b.tur());
				// Ölü rakip şampiyon (yeniden doğma sayacıyla) LoL'de herkese açık: sisten bağımsız gelir; konumu, canı ve ultisi gelmez
				if (b.olu() && b.takim() != takim) {
					l.add(new Birim(b.tur(), b.takim(), b.id(), 0, 0, b.sampiyon(), (byte) 0, (short) -3, b.rol(), b.dogma()));
				} else if (b.takim() == takim || yapi || gorunur(varliklar.get(i), takim)) {
					// Düşman şampiyonun ultisi bilinmez
					l.add(b.takim() == takim || b.tur() != MinimapPayload.SAMPIYON ? b
							: new Birim(b.tur(), b.takim(), b.id(), b.x(), b.z(), b.sampiyon(), b.can(), (short) -1, b.rol()));
				}
			}
			MinimapPayload paket = new MinimapPayload(doku, harita, l);
			takimPaketi[takim] = paket; // izleyici yayınında o takımın görüşünü seçen izleyici (A15)
			for (ServerPlayer p : oyuncular) {
				String t = Takimlar.takimi(p);
				if (t == null || takim(t) != takim || !ServerPlayNetworking.canSend(p, MinimapPayload.TYPE)) continue;
				if (!GONDERILEN.gerekli(p, paket, server.getTickCount())) continue; // değişmediyse gönderme (Ar-Ge 8 P4)
				ServerPlayNetworking.send(p, paket);
			}
		}
		// İzleyiciler (maçın dünyasındaki kadro dışı oyuncular): ortak sis (iki takımın da gördüğü; kimsenin ultisi yok),
		// tam görüşlü izleyici (Sis.serbestGorur: op hakem) her şeyi ultileriyle görür
		List<ServerPlayer> izleyiciler = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Mac.katilimciMi(p) && Mac.macIlgilisi(p) && ServerPlayNetworking.canSend(p, MinimapPayload.TYPE)) izleyiciler.add(p);
		}
		if (!izleyiciler.isEmpty()) {
			List<Birim> ortak = new ArrayList<>();
			for (int i = 0; i < herkes.size(); i++) {
				Birim b = herkes.get(i);
				if (!MinimapPayload.yapi(b.tur()) && !(gorunur(varliklar.get(i), (byte) 0) && gorunur(varliklar.get(i), (byte) 1))) continue;
				ortak.add(b.tur() != MinimapPayload.SAMPIYON ? b
						: new Birim(b.tur(), b.takim(), b.id(), b.x(), b.z(), b.sampiyon(), b.can(), (short) -1, b.rol()));
			}
			MinimapPayload ortakPaket = new MinimapPayload(doku, harita, ortak), tamPaket = new MinimapPayload(doku, harita, herkes);
			for (ServerPlayer p : izleyiciler) {
				MinimapPayload paket = Sis.serbestGorur(p) ? yayinPaketi(p, doku, harita, herkes, varliklar, takimPaketi, tamPaket) : ortakPaket;
				if (GONDERILEN.gerekli(p, paket, server.getTickCount())) ServerPlayNetworking.send(p, paket);
			}
		}
		KampBilgisi.gonder(server, oyuncular);
		KampBilgisi.izleyicilere(server, izleyiciler);
	}

	/**
	 * Tam görüşlü izleyicinin minimapi: yayında seçtiği görüşe göre (Ar-Ge 23 A15, {@link IzleyiciYayini}): seçmediyse her şey,
	 * mavi / kırmızı = o takımın paketi, iki takım = iki takımdan birinin gördüğü (ultiler açık: izleyici zaten tam bilgili).
	 */
	private static MinimapPayload yayinPaketi(ServerPlayer p, byte doku, String harita, List<Birim> herkes, List<LivingEntity> varliklar,
			MinimapPayload[] takimPaketi, MinimapPayload tamPaket) {
		String g = IzleyiciYayini.gorusAnahtari(p);
		if (g == null) return tamPaket;
		if (Takimlar.MAVI.equals(g) && takimPaketi[0] != null) return takimPaketi[0];
		if (Takimlar.KIRMIZI.equals(g) && takimPaketi[1] != null) return takimPaketi[1];
		List<Birim> l = new ArrayList<>();
		for (int i = 0; i < herkes.size(); i++) {
			Birim b = herkes.get(i);
			if (b.olu() || MinimapPayload.yapi(b.tur()) || gorunur(varliklar.get(i), (byte) 0) || gorunur(varliklar.get(i), (byte) 1)) l.add(b);
		}
		return new MinimapPayload(doku, harita, l);
	}

	/** Oyuncuya son giden minimap paketi. */
	private static final com.kuzencraft.sampiyonlar.network.DegisinceGonder GONDERILEN = new com.kuzencraft.sampiyonlar.network.DegisinceGonder();

	/** Maç bitince istemcideki minimapi temizle. */
	public static void temizle(MinecraftServer server) {
		GONDERILEN.temizle();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (ServerPlayNetworking.canSend(p, MinimapPayload.TYPE)) ServerPlayNetworking.send(p, MinimapPayload.BOS);
		}
		KampBilgisi.temizle(server);
	}

	/** Savaş sisiyle aynı sonuç ({@link Sis}: menzil, duvarlar, çalılar). Ölü rakip şampiyon görünmez. */
	private static boolean gorunur(LivingEntity e, byte takim) {
		return e != null && !Sis.gizliMi(takim == 0 ? Takimlar.MAVI : Takimlar.KIRMIZI, e);
	}

	private static byte takim(String t) {
		return (byte) (Takimlar.MAVI.equals(t) ? 0 : 1);
	}

	private static byte yuzde(LivingEntity e) {
		return (byte) Math.max(0, Math.min(100, Math.round(100 * e.getHealth() / Math.max(1, e.getMaxHealth()))));
	}

	static { MacDurumu.kaydet("Minimap", MacDurumu.DUNYA, null, b -> temizle(b.server()), b -> temizle(b.server())); } // sıfırlama defteri
}
