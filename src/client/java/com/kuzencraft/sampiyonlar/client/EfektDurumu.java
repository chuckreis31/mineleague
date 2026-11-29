package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.EfektPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** İstemci tarafı: hangi oyuncu takla atıyor, hangisi gizli. Renderer mixin'leri buradan okur. */
public final class EfektDurumu {
	/** Taklanın kaç tick süreceği (tam 360° dönüş). */
	public static final float TAKLA_SURE = 9.0F;

	private record Takla(float baslangic, float dx, float dz) {}

	private static final Map<Integer, Takla> TAKLALAR = new HashMap<>();
	private static final Map<Integer, Long> GIZLILER = new HashMap<>();
	/** Gerçek görüşle açığa çıkan görünmez birimler → bitiş zamanı (bu süre çizilir). */
	private static final Map<Integer, Long> ACIGA = new HashMap<>();

	private EfektDurumu() {}

	public static void al(EfektPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Entity e = mc.level.getEntity(p.entityId());
		switch (p.tur()) {
			case EfektPayload.TAKLA -> {
				if (e != null) {
					TAKLALAR.put(p.entityId(), new Takla(e.tickCount, p.dx(), p.dz()));
				}
			}
			case EfektPayload.GIZLILIK -> GIZLILER.put(p.entityId(), mc.level.getGameTime() + p.sure());
			case EfektPayload.ACIGA -> ACIGA.put(p.entityId(), mc.level.getGameTime() + p.sure());
			case EfektPayload.ANIMASYON -> com.kuzencraft.sampiyonlar.client.model.anim.AnimasyonDurumu.al(p.entityId(), Math.round(p.dx()), p.sure());
			case EfektPayload.BUYU -> {
				if (mc.player != null && p.entityId() == mc.player.getId()) {
					buyuBaslangic = mc.player.tickCount;
					buyuYuva = Math.round(p.dx());
				}
			}
			default -> {}
		}
	}

	/** Birinci şahıs büyü animasyonu: başladığı tick ve yuva. */
	private static int buyuBaslangic = -1000;
	private static int buyuYuva;
	public static final float BUYU_SURE = 9.0F;

	/** 0 (yok) → 1 (en uç) → 0 eğrisi; animasyon yoksa -1. */
	public static float buyuIlerleme(float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return -1;
		float t = (mc.player.tickCount + partialTick - buyuBaslangic) / BUYU_SURE;
		if (t < 0 || t >= 1) return -1;
		// Hızlı çıkış, yavaş dönüş
		return t < 0.3F ? Mth.sin(t / 0.3F * Mth.HALF_PI) : Mth.cos((t - 0.3F) / 0.7F * Mth.HALF_PI);
	}

	public static int buyuYuva() {
		return buyuYuva;
	}

	public static void temizle() {
		TAKLALAR.clear();
		GIZLILER.clear();
		ACIGA.clear();
	}

	/**
	 * Taklanın o anki açısı (radyan, 0..2π) ve dönüş ekseni. Takla yoksa null.
	 * @return {açı, eksenX, eksenZ}
	 */
	public static float[] takla(Entity e, float partialTick) {
		Takla t = TAKLALAR.get(e.getId());
		if (t == null) return null;
		float ilerleme = (e.tickCount + partialTick - t.baslangic()) / TAKLA_SURE;
		if (ilerleme >= 1.0F || ilerleme < 0.0F) {
			TAKLALAR.remove(e.getId());
			return null;
		}
		// Yumuşak başlayıp yumuşak biten dönüş
		float yumusak = ilerleme * ilerleme * (3.0F - 2.0F * ilerleme);
		float aci = yumusak * Mth.TWO_PI;
		// Öne takla: baş hareket yönüne doğru dönsün. Eksen = yukarı × yön = (dz, 0, -dx)
		return new float[] {aci, t.dz(), -t.dx()};
	}

	public static boolean gizli(Entity e) {
		Long bitis = GIZLILER.get(e.getId());
		if (bitis == null) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.level.getGameTime() >= bitis) {
			GIZLILER.remove(e.getId());
			return false;
		}
		Long acik = ACIGA.get(e.getId());
		if (acik != null && mc.level.getGameTime() < acik) return false; // gerçek görüş (kule): görünür
		return true;
	}

	/** Yerel oyuncu gizliyse kalan süre oranı (1 → 0); değilse 0. */
	public static float yerelGizlilikOrani() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return 0;
		Long bitis = GIZLILER.get(mc.player.getId());
		if (bitis == null) return 0;
		long kalan = bitis - mc.level.getGameTime();
		return kalan <= 0 ? 0 : Math.min(1.0F, kalan / 10.0F);
	}
}
