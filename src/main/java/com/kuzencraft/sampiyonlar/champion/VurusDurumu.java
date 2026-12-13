package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.VurusDurumuPayload;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Normal vuruş durumunu istemciye yollar ({@link VurusDurumuPayload}): şarjör ({@link Champion#cephane}: mermi, dolum süresi,
 * özel son mermi) ve sol tıkın yeteneğe dönüşmesi ({@link Champion#solTikYuvasi}). İstemcide {@code client/CephaneHud}
 * (mermi göstergesi, yenileme sayacı) ve sol tık yönlendirmesi okur. Her tick {@link AbilityManager} çağırır; içerik
 * değişmedikçe gitmez ({@link DegisinceGonder}; dolum bitişi mutlak tick olarak karşılaştırılır, kalan süre her tick
 * değiştiği için yeniden göndermez). Şarjörsüz şampiyona boş durum bir kez gider.
 */
public final class VurusDurumu {
	private VurusDurumu() {}

	/** Karşılaştırma anahtarı: dolum bitişi mutlak (kalan süre her tick azalır, paket yine gitmesin). */
	private record Anahtar(int kapasite, int kalan, long dolumBitis, int dolumToplam, boolean sonOzel, int solTikYuva) {}

	private static final DegisinceGonder GONDER = new DegisinceGonder();
	/** Son giden paketi boş olmayan oyuncular (boş durum bir kez gitsin, sonra her 2 sn yinelenmesin). */
	private static final Set<ServerPlayer> DOLU = Collections.newSetFromMap(new WeakHashMap<>());

	/** {@link AbilityManager} her tick çağırır (şampiyonsuzken {@code s} null). */
	static void gonder(ServerPlayer oyuncu, PlayerState s) {
		if (!ServerPlayNetworking.canSend(oyuncu, VurusDurumuPayload.TYPE)) return;
		VurusDurumuPayload p = hesapla(oyuncu, s);
		long simdi = oyuncu.level().getGameTime();
		if (p.bos()) {
			if (!DOLU.remove(oyuncu)) return;
			GONDER.unut(oyuncu);
			ServerPlayNetworking.send(oyuncu, VurusDurumuPayload.BOS);
			return;
		}
		Anahtar a = new Anahtar(p.kapasite(), p.kalan(), p.dolumKalan() > 0 ? simdi + p.dolumKalan() : -1, p.dolumToplam(), p.sonOzel(),
				p.solTikYuva());
		if (!GONDER.gerekli(oyuncu, a, oyuncu.level().getServer().getTickCount())) return;
		DOLU.add(oyuncu);
		ServerPlayNetworking.send(oyuncu, p);
	}

	/** Oyuncunun şu anki vuruş durumu (testler de okur). */
	public static VurusDurumuPayload hesapla(ServerPlayer oyuncu, PlayerState s) {
		if (s == null || s.sampiyon == null || s.statlar == null) return VurusDurumuPayload.BOS;
		long simdi = oyuncu.level().getGameTime();
		Cephane c = s.sampiyon.cephane(s);
		int yuva = s.sampiyon.solTikYuvasi(oyuncu, s);
		if (c == null) return new VurusDurumuPayload(0, 0, 0, 0, false, yuva);
		int kalan = c.kalan(simdi);
		int dolum = c.dolumKalan(simdi);
		return new VurusDurumuPayload(c.kapasite(), kalan, dolum, dolum > 0 ? c.dolumToplam(simdi) : 0, s.sampiyon.sonMermiOzel(), yuva);
	}

	static {
		// Sıfırlama defteri: yalnız "değiştiyse" kaydı silinir (sonraki durum kesin gider). DOLU bilerek kalır: silinseydi
		// maç sonunda şampiyonu kalkan oyuncuya boş durum gitmez, istemcide eski mermiler asılı kalırdı (zayıf küme, sızmaz).
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("VurusDurumu", GONDER::temizle);
	}
}
