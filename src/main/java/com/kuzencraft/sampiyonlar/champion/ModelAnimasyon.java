package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.network.EfektPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * 3B model animasyonlarının sunucu tarafı: "bu oyuncu şunu yaptı" bildirimi ({@link EfektPayload#ANIMASYON}). Sunucu yalnız
 * <b>tetikleyiciyi</b> ve (biliyorsa) süresini yollar; hangi klibin oynayacağı istemcide şampiyonun model dosyasında yazar
 * ({@code client/model/sampiyon/<Ad>Modeli} → {@code duzVurus/yuva/geriCagirma}). Model dosyası o tetikleyiciyi bağlamadıysa
 * istemci bildirimi yok sayar (eski davranış: vanilya kol sallaması).
 * <p>
 * Alıcılar: oyuncunun kendisi + onu izleyip <b>görebilenler</b> (savaş sisi / çalı / görünmezlikteki rakibin ne yaptığı
 * değiştirilmiş istemciye sızmasın). Olay başına bir paket (her tick değil); botlar ({@code FakePlayer}) kaynak olabilir.
 */
public final class ModelAnimasyon {
	/** Yetenek yuvaları 0-3 (Q, W, E, R) tetikleyici numarasıyla aynıdır. */
	public static final int DUZ_VURUS = 4;
	public static final int GERI_CAGIRMA = 5;
	/** Şampiyona özel tetikleyiciler: {@code OZEL + n} (n = 0..7); model dosyasında {@code ozel(n, klip)}. */
	public static final int OZEL = 8;
	public static final int TETIK_SAYISI = 16;

	/** Testler için: kaç bildirim yayınlandı (alıcısı olmasa da sayılır). */
	public static volatile int sayac;

	private ModelAnimasyon() {}

	/**
	 * @param tetik 0-3 yetenek yuvası, {@link #DUZ_VURUS}, {@link #GERI_CAGIRMA} ya da {@link #OZEL}{@code + n}
	 * @param sureTick klibin süresi (tick); 0 = istemci veriden bulur (bağlamanın anahtarı ya da {@code animasyon.json})
	 */
	public static void yayinla(ServerPlayer p, int tetik, int sureTick) {
		if (tetik < 0 || tetik >= TETIK_SAYISI) throw new IllegalArgumentException("bilinmeyen animasyon tetikleyicisi: " + tetik);
		gonder(p, new EfektPayload(EfektPayload.ANIMASYON, p.getId(), tetik, 0, Math.max(0, sureTick)));
	}

	/** Bu tetikleyicinin klibi hâlâ oynuyorsa keser (geri çağırma bozuldu / bitti). Başka klip oynuyorsa dokunmaz. */
	public static void dur(ServerPlayer p, int tetik) {
		gonder(p, new EfektPayload(EfektPayload.ANIMASYON, p.getId(), tetik, 0, -1));
	}

	private static void gonder(ServerPlayer p, EfektPayload efekt) {
		sayac++;
		if (ServerPlayNetworking.canSend(p, EfektPayload.TYPE)) ServerPlayNetworking.send(p, efekt);
		for (ServerPlayer izleyen : PlayerLookup.tracking(p)) {
			if (izleyen == p || !ServerPlayNetworking.canSend(izleyen, EfektPayload.TYPE)) continue;
			if (!Hedefleme.gorunur(izleyen, p)) continue; // sisteki rakibin hareketi gönderilmez
			ServerPlayNetworking.send(izleyen, efekt);
		}
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("ModelAnimasyon.sayac", () -> sayac = 0); } // sıfırlama defteri
}
