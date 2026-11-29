package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.network.TabloPayload;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tab'da rakibin bilgisi son görüldüğü hâliyle (LoL; Ar-Ge 18 H): seviye, CS ve eşyalar. Sisteki rakibin güncel değeri
 * istemciye hiç gitmez ({@link Mac#tabloSatirlari}); KDA, ölüm sayacı, büyü seçimi ve ödül herkese açıktır.
 * <p>
 * Kadrodaki şampiyon başına tek kayıt yeter: onu yalnız karşı takım "görür" (kendi takımı hep güncel bilir). Ortak sisteki
 * izleyici de aynı kaydı alır: iki takımın da gördüğü an = rakip takımın gördüğü an. Kayıt her sis hesabında
 * ({@link Sis#hesapla}) şampiyon hayattaysa ve rakibe görünüyorsa yenilenir; ölüyken (yeniden doğmayı beklerken aldığı
 * eşya) ve bağlantısı kopukken donar.
 */
final class SonGorulen {
	record Kayit(int seviye, int minyon, List<String> esyalar) {}

	/** Hiç görülmemiş rakip: başlangıç hâli. */
	private static final Kayit GORULMEDI = new Kayit(1, 0, Collections.nCopies(TabloPayload.ESYA_YUVASI, ""));

	private static final Map<UUID, Kayit> SON = new HashMap<>();

	private SonGorulen() {}

	/** Sis hesabının sonunda: şu an rakibe görünen şampiyonların kaydını yenile. */
	static void guncelle(MinecraftServer server) {
		for (Map.Entry<UUID, Mac.Istatistik> en : Mac.istatistikGirdileri()) {
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null || !p.isAlive() || p.isSpectator() || Mac.oluMu(p)) continue;
			Mac.Istatistik s = en.getValue();
			if (!Sis.rakipGordu(s.takim, p)) continue;
			Mac.seviyeGuncelle(p, s);
			SON.put(en.getKey(), new Kayit(s.seviye, s.minyon, List.copyOf(Dukkan.ikonlar(s.esyalar))));
		}
	}

	/** Karşı takımın bu şampiyon için bildiği. */
	static Kayit bilinen(UUID sampiyon) {
		return SON.getOrDefault(sampiyon, GORULMEDI);
	}

	static { MacDurumu.kaydet("SonGorulen", SON::clear); } // sıfırlama defteri
}
