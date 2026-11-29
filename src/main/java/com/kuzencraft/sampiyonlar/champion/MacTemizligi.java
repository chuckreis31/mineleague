package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Maç başı (ve sonu) temizliğinin şampiyon tarafı: maç öncesi kum havuzunda (seviye 18) ya da seçim aşamasında bırakılan
 * bütün şampiyon kaynaklı izler kalkar; maç herkes için temiz başlar (ör. Kor Kız'ın seçimde çağırdığı ayı maça taşınmaz).
 * Artık tek zincir yok: her yardımcı kendini sıfırlama defterine ({@link MacDurumu}) kaydeder; bu sınıf yalnız ortak
 * çekirdeği kaydeder:
 * <ol>
 *   <li>Oyuncunun şampiyon durumu: {@link Champion#birakildi} + yeni {@link PlayerState} (veri, yükler, enerji, beklemeler).</li>
 *   <li>Şampiyonların ortak kayıtları ve kalıcı oyuncu verileri: {@link Champion#macTemizligi} (sunucu duruşunda boş
 *       listeyle: yalnız statik kayıtlar).</li>
 *   <li>Dünyadaki çağrılmış yoldaşlar ({@link Yoldas}).</li>
 *   <li>Emilim (sarı can) sıfırlanır.</li>
 * </ol>
 * Alanlar, mermiler, kitle kontrol, kalkanlar, lanet, görseller... kendi sınıflarında {@code static { MacDurumu.kaydet(...) }}
 * ile (sıra gereken yerde: Yutma KK'dan, Kamuflaj Görünmezlik'ten önce, {@link GorselEfekt} en sonda). <b>Yeni bir ortak
 * yardımcı süreli kayıt tutuyorsa</b> ona {@code hepsiniTemizle()} yazıp sınıfında kaydet; şampiyona özel static kayıt →
 * {@link Champion#macTemizligi}.
 */
public final class MacTemizligi {
	private MacTemizligi() {}

	/** Mac.init çağırır. */
	public static void kaydet() {
		MacDurumu.Is cekirdek = b -> {
			// Bir oyuncunun / şampiyonun temizliğindeki hata ötekilerinkini atlatmasın (defter yalnız kaydın tamamını korur)
			for (ServerPlayer p : b.oyuncular()) HataKalkani.calistir("maç temizliği (" + p.getScoreboardName() + ")", () -> AbilityManager.durumuYenile(p));
			for (Champion c : ChampionRegistry.all()) HataKalkani.calistir(c.id() + ".macTemizligi", () -> c.macTemizligi(b.oyuncular()));
		};
		MacDurumu.kaydet("MacTemizligi (şampiyonlar)", MacDurumu.OYUNCU, cekirdek, cekirdek, cekirdek);
		MacDurumu.Is yoldas = b -> yoldaslariKaldir(b.server());
		MacDurumu.kaydet("MacTemizligi.yoldaslar", MacDurumu.OYUNCU, yoldas, yoldas, yoldas);
		MacDurumu.Is emilim = b -> {
			for (ServerPlayer p : b.oyuncular()) p.setAbsorptionAmount(0);
		};
		MacDurumu.kaydet("MacTemizligi.emilim", MacDurumu.SON - 1, emilim, emilim, null);
	}

	/** Bütün boyutlardaki çağrılmış yoldaşlar (sahibi kim olursa olsun). */
	private static void yoldaslariKaldir(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			List<Yoldas> liste = new ArrayList<>();
			for (Entity e : level.getAllEntities()) {
				if (e instanceof Yoldas y) liste.add(y);
			}
			liste.forEach(Yoldas::bitir);
		}
	}
}
