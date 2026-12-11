package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.TabEkPayload;
import com.kuzencraft.sampiyonlar.stat.Runler;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tab tablosunun ekleri (Ar-Ge 23 A10): kadrodaki her şampiyonun ana rünü + ikincil ağacı, başlıkta takımların yıktığı
 * kule ve Hiçlik Larvası yükü ({@link TabEkPayload}). Maç sürerken saniyede bir, yalnız maç ilgililerine
 * ({@code Mac.macIlgilisi}) ve yalnız değişince. Bunlar LoL'de herkese açık bilgidir: rakibin sisteki güncel durumu (seviye,
 * eşya) bu pakete girmez, o {@code SonGorulen} kuralıyla Tab tablosunda kalır.
 */
public final class TabEkBilgisi {
	public static final int ARALIK = 20;
	private static final DegisinceGonder GIDEN = new DegisinceGonder();

	private TabEkBilgisi() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (sv.getTickCount() % ARALIK == 7 && Mac.asama() == Mac.Asama.OYUN) gonder(sv);
		});
		com.kuzencraft.sampiyonlar.champion.OyuncuCikisi.dinle("tab ekleri", GIDEN::unut);
	}

	/** Herkese aynı paket (gizli bilgi yok). */
	public static TabEkPayload paket(MinecraftServer sv) {
		List<TabEkPayload.Run> runler = new ArrayList<>();
		for (ServerPlayer p : Mac.katilimcilar(sv)) {
			Runler.Sayfa s = Runler.sayfa(p);
			if (s == null || s.ana() == null || s.ana().isEmpty()) continue;
			String agac = s.ikincil().isEmpty() ? "" : s.ikincilAgac();
			runler.add(new TabEkPayload.Run(p.getScoreboardName(), s.ana(), agac == null ? "" : agac));
		}
		return new TabEkPayload(runler, List.of(MacSonu.kule(Takimlar.MAVI), MacSonu.kule(Takimlar.KIRMIZI)),
				List.of(Larvalar.yuk(Takimlar.MAVI), Larvalar.yuk(Takimlar.KIRMIZI)));
	}

	public static void gonder(MinecraftServer sv) {
		TabEkPayload p = null;
		int simdi = sv.getTickCount();
		for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
			if (!Mac.macIlgilisi(o) || !ServerPlayNetworking.canSend(o, TabEkPayload.TYPE)) continue;
			if (p == null) p = paket(sv);
			if (GIDEN.gerekli(o, p, simdi)) ServerPlayNetworking.send(o, p);
		}
	}

	static { MacDurumu.kaydet("TabEkBilgisi", GIDEN::temizle); } // sıfırlama defteri
}
