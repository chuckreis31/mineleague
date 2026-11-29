package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ping (LoL'deki gibi): oyuncu baktığı yeri ya da birimi işaretler; yalnız takım arkadaşları (kendisi dahil) görür:
 * dünyada simge + kısa ses, minimapte simge ({@code GorselEfekt.ping} → istemcide {@code efekt.PingGorseli}), sohbette
 * "Ad: Tehlike!" satırı. Sunucu doğrular: takımsız oyuncu ping atamaz, rakibe hiçbir şey gitmez, sisteki (takımın
 * görmediği) birim işaretlenemez (yalnız yer pinglenir), spam sınırı ({@link #SINIR} pingi {@link #PENCERE} tick'te).
 * Rakip birim (şampiyon, yapı, minyon, canavar) üstüne genel ping "Saldır: ad" olur.
 */
public final class Pingler {
	public static final int GENEL = 0, TEHLIKE = 1, GERI_CEKIL = 2, GELIYORUM = 3, KAYIP = 4, YARDIM = 5, TOTEM = 6, SALDIR = 7;
	/** Çeviri anahtarı ekleri (sampiyonlar.ping.tur.<ek>), türe göre. */
	public static final String[] ADLAR = {"genel", "tehlike", "geri_cekil", "geliyorum", "kayip", "yardim", "totem", "saldir"};
	/** LoL'deki gibi: kısa sürede çok ping atılınca bir süre susturulur. 5 sn'de en çok 6 ping. */
	public static final int SINIR = 6, PENCERE = 100;
	/** Ping atılan nokta oyuncudan en çok bu kadar uzakta olabilir (blok). */
	public static final double MENZIL = 320;

	private static final Map<UUID, ArrayDeque<Integer>> GECMIS = new HashMap<>();
	/** Testler için: sunucunun kabul ettiği ping sayısı. */
	public static int kabul;

	private Pingler() {}

	/**
	 * Pingi doğrular ve takıma yollar.
	 * @return hata kodu ({@link Ceviri#kod}) ya da null
	 */
	public static String gonder(ServerPlayer p, int tur, Vec3 konum, int hedefId) {
		String takim = Mac.katilimciTakimi(p); // maç sürerken yalnız kadro: eski takımı kalmış maç dışı oyuncu takımsızdır (M1)
		if (takim == null) return Ceviri.kod("sampiyonlar.ping.takimsiz");
		if (tur < 0 || tur > TOTEM || konum == null || !Double.isFinite(konum.x + konum.y + konum.z)) return null;
		if (konum.distanceToSqr(p.position()) > MENZIL * MENZIL) return null;
		MinecraftServer server = p.level().getServer();
		int simdi = server.getTickCount();
		ArrayDeque<Integer> g = GECMIS.computeIfAbsent(p.getUUID(), u -> new ArrayDeque<>());
		while (!g.isEmpty() && simdi - g.peekFirst() >= PENCERE) g.pollFirst();
		if (g.size() >= SINIR) return Ceviri.kod("sampiyonlar.ping.spam");
		g.addLast(simdi);

		// Birim: aynı dünyada, yaşıyor ve takım onu görüyor (sisteki rakip işaretlenemez)
		Entity hedef = hedefId >= 0 ? p.level().getEntity(hedefId) : null;
		if (!(hedef instanceof LivingEntity le) || !le.isAlive() || hedef.isSpectator() || hedef.distanceToSqr(p) > MENZIL * MENZIL
				|| !Sis.izleyenAlir(p, hedef)) {
			hedef = null;
		}
		if (hedef != null) {
			konum = hedef.position();
			if (tur == GENEL && !takim.equals(takimi(hedef))) tur = SALDIR;
		}
		kabul++;
		Component satir = sohbet(p, tur, hedef);
		for (ServerPlayer o : alicilar(server, takim)) {
			GorselEfekt.ping(o, konum, tur, hedef == null ? -1 : hedef.getId(), p.getId());
			o.sendSystemMessage(satir);
		}
		return null;
	}

	/** Pingi alacak oyuncular: aynı takımdakiler (gönderen dahil). Rakip ve takımsız (izleyici) almaz. */
	public static List<ServerPlayer> alicilar(MinecraftServer server, String takim) {
		List<ServerPlayer> r = new ArrayList<>();
		for (ServerPlayer o : server.getPlayerList().getPlayers()) {
			if (takim.equals(Mac.katilimciTakimi(o))) r.add(o);
		}
		return r;
	}

	/** Sohbet satırı: "Ad: Tehlike!" ya da "Ad: Saldır → Kule". */
	public static MutableComponent sohbet(ServerPlayer p, int tur, Entity hedef) {
		MutableComponent tm = Component.translatable("sampiyonlar.ping.tur." + ADLAR[tur]);
		MutableComponent m = hedef == null
				? Component.translatable("sampiyonlar.ping.sohbet", p.getName(), tm)
				: Component.translatable("sampiyonlar.ping.sohbet_hedef", p.getName(), tm, ad(hedef));
		return m.withStyle(tur == SALDIR || tur == TEHLIKE || tur == GERI_CEKIL ? ChatFormatting.RED : ChatFormatting.AQUA);
	}

	/** Birimin pingde görünen adı (şampiyon adı, yapı, canavar...). */
	public static MutableComponent ad(Entity e) {
		if (e instanceof ServerPlayer o) {
			var d = AbilityManager.durum(o);
			return d != null && d.sampiyon != null ? Ceviri.sampiyonAdi(d.sampiyon) : o.getName().copy();
		}
		String k;
		if (e instanceof Kukla) k = "kukla";
		else if (e instanceof Kule) k = "kule";
		else if (e instanceof Inhibitor) k = "inhibitor";
		else if (e instanceof Nexus) k = "nexus";
		else if (e instanceof Minyon) k = "minyon";
		else if (e instanceof Totem t) k = t.kontrol() ? "kontrol_totemi" : "totem";
		else if (e instanceof EpikCanavar c) k = c.tur().startsWith("ejder:") || c.tur().equals("kadim") ? "ejderha"
				: c.tur().equals("baron") ? "baron" : "epik";
		else if (e instanceof NehirYengeci) k = "yengec";
		else if (e instanceof OrmanCanavari) k = "canavar";
		else return e.getName().copy();
		return Component.translatable("sampiyonlar.ping.ad." + k);
	}

	/** Birimin takımı (oyuncu, minyon, yapı, totem; diğerleri skor tablosundan; tarafsız canavar null). */
	public static String takimi(Entity e) {
		if (e instanceof ServerPlayer o) return Takimlar.takimi(o);
		if (e instanceof Minyon m) return m.takim();
		if (e instanceof Totem t) return t.takim();
		if (e instanceof VadiYapisi y) return y.takim();
		return Gecitler.takimi(e);
	}

	/** Oyuncu çıkınca / testler. */
	public static void sifirla(UUID u) {
		GECMIS.remove(u);
	}

	public static void sifirla() {
		GECMIS.clear();
	}

	static { MacDurumu.sunucuDurunca("Pingler", Pingler::sifirla); MacDurumu.kanca("Pingler.kabul", () -> kabul = 0); } // sıfırlama defteri
}
