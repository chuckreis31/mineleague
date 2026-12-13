package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import java.util.List;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Şampiyon Vadi'de kalır (kullanıcı, 21 Kasım 2026: Vadi'yi hayatta kalma dünyasına kurunca test için seçtiği şampiyon maçtan
 * sonra da kaldı, dünyada şampiyon skiniyle dolaştı). Yalnız Vadi <b>gerçek dünyaya yerleştirildiyse</b> ({@link #etkin});
 * ayrı Vadi boyutu kurulumunda (Vadi sunucusu) ve eski elle işaretli haritada hiçbir şey yapmaz.
 * <ul>
 *   <li><b>Maç sonu</b> (nexus, teslim, {@code /vadi bitir}, iptal; {@link MacDurumu} maç sonu evresi): kadrodaki çevrimiçi
 *       oyuncuların şampiyonu bırakılır ({@code /sampiyon birak} yolu: statlar, model, skin, HUD). Vadi kalkanı eşya/statları
 *       bundan <b>sonra</b> ({@code Mac.sifirla} → {@code Kalkan.cik}) geri yazar: bırakma kalkanın geri verdiğini ezmez.
 *       Sunucu duruşunda kadro ({@code Mac} sıfırlanmadan önce) aynı; maç biterken çevrimdışı olan / sunucu çökünce kalkanı
 *       dolu giren oyuncu girişte ({@link #kadroDondu}).</li>
 *   <li><b>Alanın dışı:</b> maçta olmayan (seçimde / maçta kadroda değil) oyuncu Vadi alanının ({@link VadiAlani#icinde})
 *       dışındaysa şampiyonu bir kez bırakılır, sohbette kısa bilgi. Her tick bakılır: alandan çıkan, girişte zaten dışarıda
 *       olan (sunucu yeniden açıldı: seçim oyuncu verisinde kalıcı), başka boyuttaki (Nether...) oyuncu. Alanın içinde maç dışı
 *       seçim (antrenman) serbest.</li>
 *   <li><b>Alanın dışında seçim reddedilir</b> ({@link #secimEngellendi}): {@code /sampiyon}, {@code /sampiyon sec}, seçim
 *       ekranı. Mesajda Vadi'nin ortası; op'a tıklanır "Vadi'ye git" ({@code /vadi git}).</li>
 * </ul>
 * Bot ve başka sahte oyuncular etkilenmez (botlar maçla gelip maçla gider).
 */
public final class VadiDisiSampiyon {
	private VadiDisiSampiyon() {}

	/** Testler için: alan dışında / maç sonunda bırakılan şampiyon sayısı ve reddedilen seçim sayısı. */
	public static int birakilan, macSonuBirakilan, reddedilen;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(VadiDisiSampiyon::tick);
	}

	/** Vadi gerçek dünyaya yerleştirildi mi (kurallar yalnız o zaman)? */
	public static boolean etkin(MinecraftServer server) {
		VadiYerlesimi y = VadiAlani.sunucuYerlesimi(server);
		return y != null && !y.ayriBoyut();
	}

	/** Maçın içinde mi (seçimde ya da maçta kadroda): kuralları maç koyar. */
	private static boolean macta(ServerPlayer p) {
		return Mac.secimde(p) || Mac.mactaMi(p);
	}

	private static boolean sampiyonlu(ServerPlayer p) {
		return p.hasAttached(Sampiyonlar.SECILI_SAMPIYON);
	}

	// --- Alanın dışı -----------------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		if (!etkin(server)) return;
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (p instanceof FakePlayer || !sampiyonlu(p) || macta(p)) continue;
			if (VadiAlani.icinde(p)) continue; // yatay: alanın üstünde uçan / zıplayan da içeride
			birak(p, HaritaTanimi.alandaki(server).metin("sampiyonlar.vadidisi.birakildi")); // alanın haritasının adı
			birakilan++;
		}
	}

	private static void birak(ServerPlayer p, String mesaj) {
		AbilityManager.sampiyonSec(p, null); // /sampiyon birak yolu
		p.sendSystemMessage(Component.translatable(mesaj).withStyle(ChatFormatting.YELLOW));
	}

	/**
	 * Seçim kapısı ({@code ModNetworking.sec}, {@code /sampiyon} ekranı): yerleştirilmiş Vadi'nin sunucusunda alanın dışında maç
	 * dışı şampiyon seçilmez; oyuncuya nedeni ve Vadi'nin yeri (op'a tıklanır {@code /vadi git}) yazılır.
	 * @return reddedildiyse true (mesaj gönderildi)
	 */
	public static boolean secimEngellendi(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		if (server == null || p instanceof FakePlayer || !etkin(server) || macta(p) || VadiAlani.icinde(p)) return false;
		reddedilen++;
		p.sendSystemMessage(secilemezMesaji(server, p));
		return true;
	}

	/** Seçim reddi mesajı (testler tıklanır komutu buradan okur). */
	public static MutableComponent secilemezMesaji(MinecraftServer server, ServerPlayer p) {
		VadiYerlesimi y = VadiAlani.sunucuYerlesimi(server);
		BoundingBox a = y == null ? null : y.alan();
		String x = a == null ? "?" : String.valueOf(a.getCenter().getX()), z = a == null ? "?" : String.valueOf(a.getCenter().getZ());
		MutableComponent m = Component.translatable(HaritaTanimi.alandaki(server).metin("sampiyonlar.vadidisi.secilemez"), x, z).withStyle(ChatFormatting.YELLOW);
		if (Lobi.yetkili(p)) {
			String komut = "/" + KomutDili.yol(KomutDili.dil(p), "vadi git");
			m.append(" ").append(Component.translatable("sampiyonlar.vadidisi.git_dugme").withStyle(st -> st.withColor(ChatFormatting.AQUA)
					.withUnderlined(true).withClickEvent(new ClickEvent.RunCommand(komut))
					.withHoverEvent(new HoverEvent.ShowText(Component.translatable(HaritaTanimi.alandaki(server).metin("sampiyonlar.vadidisi.git_ipucu"))))));
		}
		return m;
	}

	// --- Maç sonu --------------------------------------------------------------------------------------------------------

	/** Maç bitti (oyuncular = kadronun çevrimiçileri): şampiyonlar bırakılır. Kalkan sonra geri verir ({@code Mac.sifirla}). */
	private static void macSonu(MinecraftServer server, List<ServerPlayer> oyuncular) {
		if (server == null || !etkin(server)) return;
		for (ServerPlayer p : oyuncular) {
			if (p instanceof FakePlayer || !sampiyonlu(p)) continue;
			birak(p, "sampiyonlar.vadidisi.mac_bitti");
			macSonuBirakilan++;
		}
	}

	/** Sunucu duruyor: maç bellekten gitmeden önce kadronun şampiyonu bırakılır (oyuncu verisine bırakılmış yazılır). */
	private static void sunucuDur(MinecraftServer server) {
		if (server == null || !etkin(server)) return;
		macSonu(server, server.getPlayerList().getPlayers().stream().filter(VadiDisiSampiyon::macta).toList());
	}

	/**
	 * Kalkanı dolu ama maçı yok oyuncu girdi ({@code Kalkan.geldi}: maç biterken çevrimdışıydı ya da sunucu maçta çöktü): maç
	 * sonunun bırakması (oyuncu dünyaya yerleşince). Alanın içinde girse de şampiyon kalmaz.
	 */
	public static void kadroDondu(ServerPlayer p) {
		if (p instanceof FakePlayer) return;
		VadiBoyutu.girisSonrasi(() -> {
			MinecraftServer server = p.level().getServer();
			if (p.isRemoved() || p.hasDisconnected() || server == null || !etkin(server) || macta(p) || !sampiyonlu(p)) return;
			birak(p, "sampiyonlar.vadidisi.mac_bitti");
			macSonuBirakilan++;
		});
	}

	static {
		// Sıfırlama defteri: maç sonunda oyuncu durumları yenilendikten sonra (MacTemizligi = OYUNCU), kalkan çıkışından önce
		// (Mac.sifirla'nın oyuncu döngüsü defterin ardından); sunucu duruşunda Mac'in kaydı (DUNYA) kadroyu silmeden önce
		MacDurumu.kaydet("VadiDisiSampiyon", MacDurumu.OYUNCU + 1, null, b -> macSonu(b.server(), b.oyuncular()), null);
		MacDurumu.kaydet("VadiDisiSampiyon.sunucuDur", MacDurumu.DUNYA - 100, null, null, b -> sunucuDur(b.server()));
		MacDurumu.kanca("VadiDisiSampiyon.sayac", () -> birakilan = macSonuBirakilan = reddedilen = 0);
	}
}
