package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Kanal yeteneği (LoL "channel"): oyuncu {@code tick} boyunca kanal yapar, süre dolunca {@code bitince} çalışır.
 * Sersemletme, havaya kaldırma, susturma, büyüleme, korku, dönüşüm, bastırma ve ölüm kanalı keser ({@code kesilince}).
 * Kökleme ve yavaşlatma kesmez (LoL'deki gibi). {@code yerindeKal} true ise oyuncu kanal boyunca yürüyemez ve zıplayamaz
 * (Şerif Nişancı'nın Kozunu Oyna'sı). Oyuncu başına aynı anda bir kanal; yenisi eskisini keser.
 * <p>{@link #suruyor} her tick çağrılır (kanal sırasında hedef menzilden çıktı mı gibi kontroller): false dönerse kanal kesilir.
 */
public final class Kanal {
	private static final Identifier HIZ = Sampiyonlar.id("kanal_hiz");
	private static final Identifier ZIPLAMA = Sampiyonlar.id("kanal_ziplama");

	public interface Kosul {
		boolean suruyor(ServerPlayer oyuncu, int gecen);
	}

	private static final class Kayit {
		final ServerPlayer oyuncu;
		final int toplam;
		int gecen;
		final Runnable bitince, kesilince;
		final Kosul kosul;
		final boolean yerindeKal;

		Kayit(ServerPlayer oyuncu, int toplam, Runnable bitince, Runnable kesilince, Kosul kosul, boolean yerindeKal) {
			this.oyuncu = oyuncu;
			this.toplam = toplam;
			this.bitince = bitince;
			this.kesilince = kesilince;
			this.kosul = kosul;
			this.yerindeKal = yerindeKal;
		}
	}

	private static final Map<UUID, Kayit> KANALLAR = new HashMap<>();

	private Kanal() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Kayit k : new ArrayList<>(KANALLAR.values())) tick(k);
		});
	}

	/**
	 * Kanal başlatır. @param bitince süre dolunca (kesilmeden) @param kesilince kesilirse (null olabilir)
	 * @param kosul her tick: false → kesilir (null olabilir)
	 */
	public static void baslat(ServerPlayer oyuncu, int tick, boolean yerindeKal, Kosul kosul, Runnable bitince, Runnable kesilince) {
		kes(oyuncu);
		Kayit k = new Kayit(oyuncu, Math.max(1, tick), bitince, kesilince, kosul, yerindeKal);
		KANALLAR.put(oyuncu.getUUID(), k);
		if (yerindeKal) {
			var hiz = oyuncu.getAttribute(Attributes.MOVEMENT_SPEED);
			if (hiz != null) hiz.addOrUpdateTransientModifier(new AttributeModifier(HIZ, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			var zip = oyuncu.getAttribute(Attributes.JUMP_STRENGTH);
			if (zip != null) zip.addOrUpdateTransientModifier(new AttributeModifier(ZIPLAMA, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	public static boolean aktif(ServerPlayer oyuncu) {
		return KANALLAR.containsKey(oyuncu.getUUID());
	}

	/** Kanalın ilerlemesi (0..1; kanal yoksa 0). */
	public static double ilerleme(ServerPlayer oyuncu) {
		Kayit k = KANALLAR.get(oyuncu.getUUID());
		return k == null ? 0 : k.gecen / (double) k.toplam;
	}

	/** Süren kanalı keser ({@code kesilince} çalışır). */
	public static void kes(ServerPlayer oyuncu) {
		Kayit k = KANALLAR.remove(oyuncu.getUUID());
		if (k == null) return;
		serbest(k);
		if (k.kesilince != null) Baglam.calistir(k.oyuncu, "kanal kesilmesi", k.kesilince);
	}

	/** Kanalı keser mi? Kökleme ve yavaşlatma kesmez. */
	public static boolean kesenEtki(ServerPlayer p) {
		return KitleKontrol.sersemMi(p) || KitleKontrol.susturulduMu(p) || KitleKontrol.havadaMi(p);
	}

	private static void tick(Kayit k) {
		ServerPlayer p = k.oyuncu;
		if (KANALLAR.get(p.getUUID()) != k) return;
		// İzleyici = maçta ölü (isAlive doğru kalır): ölünün kanalı sürmez (AbilityManager.oyuncuOldu zaten keser; bu ikinci kilit)
		if (!p.isAlive() || p.isRemoved() || p.isSpectator() || kesenEtki(p) || !kosulSuruyor(k)) {
			if (p.isAlive() && !p.isSpectator() && kesenEtki(p)) p.sendOverlayMessage(Component.translatable("sampiyonlar.kanal.kesildi"));
			kes(p);
			return;
		}
		if (++k.gecen >= k.toplam) {
			KANALLAR.remove(p.getUUID());
			serbest(k);
			if (k.bitince != null) Baglam.calistir(p, "kanal bitişi", k.bitince);
		}
	}

	/** Kanalın koşulu (şampiyon geri çağrısı): hata verirse kanal kesilir, sunucu sürer. */
	private static boolean kosulSuruyor(Kayit k) {
		if (k.kosul == null) return true;
		boolean[] surer = {false};
		Baglam.calistir(k.oyuncu, "kanal koşulu", () -> surer[0] = k.kosul.suruyor(k.oyuncu, k.gecen));
		return surer[0];
	}

	private static void serbest(Kayit k) {
		if (!k.yerindeKal) return;
		var hiz = k.oyuncu.getAttribute(Attributes.MOVEMENT_SPEED);
		if (hiz != null) hiz.removeModifier(HIZ);
		var zip = k.oyuncu.getAttribute(Attributes.JUMP_STRENGTH);
		if (zip != null) zip.removeModifier(ZIPLAMA);
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün kanallar sessizce biter ({@code bitince}/{@code kesilince} çalışmaz). */
	public static void hepsiniTemizle() {
		for (Kayit k : new ArrayList<>(KANALLAR.values())) serbest(k);
		KANALLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Kanal", Kanal::hepsiniTemizle); } // sıfırlama defteri
}
