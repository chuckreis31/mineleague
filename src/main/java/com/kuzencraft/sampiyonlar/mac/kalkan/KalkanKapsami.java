package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Vadi kalkanının kapsamı (Ar-Ge 14 "kime, ne zaman"): ağ duvarı, harita kodları ve istemci tuş ayarı yalnız kalkan altındaki
 * oyuncuya uygulanır. Karar tek yerde, {@link #altinda}; sunucu iş parçacığı her tick gerçek oyuncuları tarar, girişte
 * {@link KalkanBildirimi#girdi}, çıkışta {@link KalkanBildirimi#cikti} çağrılır ve ağ iş parçacığının okuduğu
 * {@link #korunuyor} kümesi güncellenir (Netty iş parçacığı maç durumuna dokunmaz).
 */
public final class KalkanKapsami {
	private KalkanKapsami() {}

	/** Kalkan altındaki gerçek oyuncular (ağ iş parçacığı da okur). Botlar (sahte oyuncu) ağdan paket yollamaz, girmez. */
	private static final Set<UUID> KORUNAN = ConcurrentHashMap.newKeySet();

	/**
	 * Bu oyuncu şu an kalkan altında mı: yaşam döngüsünün tek kaynağı {@link Kalkan#kalkanda} (kasası var: maç kadrosu
	 * {@code /vadi baslat}'ta kilitlendi; maç bitip Vadi'den dönünce, iptalde, sunucu duruşunda ya da maç yokken girişte geri
	 * verilir). Maç yokken (kum havuzu, takımda beklerken) kalkan yok. K2'nin bütün katmanları yalnız buradan sorar. Yalnız
	 * sunucu iş parçacığında.
	 */
	public static boolean altinda(ServerPlayer p) {
		return Kalkan.kalkanda(p);
	}

	/** Ağ iş parçacığından: bu oyuncu (son tick'teki taramaya göre) kalkan altında mı. */
	public static boolean korunuyor(UUID oyuncu) {
		return KORUNAN.contains(oyuncu);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(KalkanKapsami::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID u = handler.getPlayer().getUUID();
			server.execute(() -> {
				KORUNAN.remove(u);
				KalkanBildirimi.unut(u);
			});
		});
	}

	static void tick(MinecraftServer sv) {
		if (KORUNAN.isEmpty() && Mac.asama() == Mac.Asama.BEKLEME) return; // maç yok: tarama gerekmez
		Set<UUID> simdi = new HashSet<>();
		List<ServerPlayer> giren = new ArrayList<>();
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer || !altinda(p)) continue;
			simdi.add(p.getUUID());
			if (KORUNAN.add(p.getUUID())) giren.add(p);
		}
		for (UUID u : List.copyOf(KORUNAN)) {
			if (simdi.contains(u)) continue;
			KORUNAN.remove(u);
			ServerPlayer p = sv.getPlayerList().getPlayer(u);
			if (p != null) KalkanBildirimi.cikti(p);
		}
		for (ServerPlayer p : giren) KalkanBildirimi.girdi(p);
	}

	/** Testler / sunucu duruşu: kapsam boşalır (çıkış bildirimi yollanmaz). */
	public static void sifirla() {
		KORUNAN.clear();
	}

	static { MacDurumu.sunucuDurunca("KalkanKapsami", KalkanKapsami::sifirla); } // sıfırlama defteri
}
