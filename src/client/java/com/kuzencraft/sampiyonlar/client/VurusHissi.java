package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Otomatik saldırının vuruş hissi (yalnız vuran oyuncu görür/duyar):
 * <ul>
 *   <li>İsabet: nişangahın çevresinde kısa beyaz işaret (kritikte altın), isabet noktasında kıvılcım; yapıya (kule,
 *       inhibitör, nexus) vurunca taş kırıntısı ve örs tınısı.</li>
 *   <li>Menzil dışı: kırmızı çarpı + "Menzil dışı" yazısı ve boşa savrulma sesi.</li>
 *   <li>Korunan yapı: gri işaret + "Korunuyor" yazısı ve kalkan sesi.</li>
 * </ul>
 * Ayrıca {@link #nisandaki}: yakın dövüşte nişangah yapının taşına denk gelse de (vanilla seçimi bloğu bulur) arkadaki
 * yapıyı hedef alır.
 */
public final class VurusHissi implements HudElement {
	/** Test için: son gelen sonuç, hedef ve toplam bildirim sayısı. */
	public static volatile int sonSonuc = -1, sonHedef = -1, sayac;
	private static volatile long zaman;
	private static volatile int gosterilen = -1;

	/** İşaretlerin ekranda kalma süresi (ms). */
	private static final long ISABET_MS = 260, BOS_MS = 700;

	/** Bağlantı kesilince / yeni dünyada ({@link IstemciDurumu}): nişangah işareti asılı kalmasın. */
	public static void sifirla() {
		gosterilen = -1;
		zaman = 0;
	}

	public static void al(VurusPayload p) {
		Minecraft mc = Minecraft.getInstance();
		sonSonuc = p.sonuc();
		sonHedef = p.hedefId();
		sayac++;
		zaman = Util.getMillis();
		gosterilen = p.sonuc();
		if (mc.level == null || mc.player == null) return;
		Entity e = mc.level.getEntity(p.hedefId());
		boolean yapi = e instanceof Yapi;
		switch (p.sonuc()) {
			case VurusPayload.ISABET, VurusPayload.KRITIK -> {
				if (e != null) kivilcim(mc, e, yapi, p.sonuc() == VurusPayload.KRITIK);
				if (yapi) {
					// Taşa çarpma: tok taş vuruşu + ince örs tınısı
					mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.STONE_HIT, 0.7F, 1.0F));
					mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ANVIL_LAND, 1.9F, 0.22F));
				} else if (p.sonuc() == VurusPayload.KRITIK) {
					mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.7F));
				}
			}
			case VurusPayload.MENZIL_DISI -> mc.getSoundManager().play(SimpleSoundInstance.forUI(com.kuzencraft.sampiyonlar.mac.ModSesleri.MENZIL_DISI, 1.0F, 0.8F));
			case VurusPayload.KORUNUYOR -> mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SHIELD_BLOCK.value(), 0.8F, 0.6F));
			default -> {}
		}
	}

	/** İsabet noktasında kıvılcım; yapıda vurulan taşın kırıntıları. */
	private static void kivilcim(Minecraft mc, Entity e, boolean yapi, boolean kritik) {
		LocalPlayer p = mc.player;
		Vec3 goz = p.getEyePosition();
		AABB k = e.getBoundingBox();
		Vec3 nokta = null;
		BlockState tas = Blocks.STONE_BRICKS.defaultBlockState();
		double uzak = goz.distanceTo(k.getCenter()) + Math.max(k.getXsize(), k.getYsize());
		Vec3 son = goz.add(p.getLookAngle().scale(uzak));
		if (yapi) {
			// Nişangah yapının taşına denk geliyorsa kıvılcım tam o taşta çıksın
			BlockHitResult b = p.level().clip(new ClipContext(goz, son, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (b.getType() == HitResult.Type.BLOCK && yapiTasi(e, b.getLocation())) {
				nokta = b.getLocation();
				BlockState s = p.level().getBlockState(b.getBlockPos());
				if (!s.isAir()) tas = s;
			}
		}
		if (nokta == null) nokta = k.inflate(0.1).clip(goz, son).orElse(null);
		if (nokta == null) nokta = k.clip(goz, k.getCenter()).orElse(k.getCenter()); // menzilli: hedefin bize bakan yüzü
		// Kıvılcımlar vurana doğru saçılsın
		Vec3 geri = goz.subtract(nokta).normalize().scale(0.12);
		var r = p.getRandom();
		int adet = kritik ? 10 : 6;
		for (int i = 0; i < adet; i++) {
			mc.level.addParticle(kritik ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.CRIT, nokta.x, nokta.y, nokta.z,
					geri.x + (r.nextDouble() - 0.5) * 0.35, geri.y + r.nextDouble() * 0.25, geri.z + (r.nextDouble() - 0.5) * 0.35);
		}
		if (yapi) {
			BlockParticleOption kirinti = new BlockParticleOption(ParticleTypes.BLOCK, tas);
			for (int i = 0; i < 10; i++) {
				mc.level.addParticle(kirinti, nokta.x, nokta.y, nokta.z, geri.x + (r.nextDouble() - 0.5) * 0.3, r.nextDouble() * 0.2,
						geri.z + (r.nextDouble() - 0.5) * 0.3);
			}
			for (int i = 0; i < 4; i++) {
				mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, nokta.x, nokta.y, nokta.z, (r.nextDouble() - 0.5) * 0.4,
						r.nextDouble() * 0.3, (r.nextDouble() - 0.5) * 0.4);
			}
		}
	}

	/**
	 * Blok noktası bu yapının taşı mı? Haritadaki taş yapı varlığın kutusundan taşabilir (nexus kristali; hazır haritada
	 * nexusun bariyer halkası): payı {@link Yapi#tasPayi()}.
	 */
	private static boolean yapiTasi(Entity e, Vec3 blokNoktasi) {
		double pay = e instanceof Yapi y ? y.tasPayi() : 1.5;
		return e.getBoundingBox().inflate(pay, 1.0, pay).contains(blokNoktasi);
	}

	/**
	 * Nişangah ışınının değdiği en yakın rakip canlı. Vanilla seçimi yapının taş bloklarını bulup arkadaki kule / nexus
	 * varlığını kaçırıyordu (yakın dövüşte kuleye vuruş hiç gitmiyordu): ışın bir yapının taşına çarpıyorsa yapı hedeftir.
	 * Duvarın arkasındaki diğer canlılar seçilmez.
	 */
	public static LivingEntity nisandaki(LocalPlayer p, double menzil) {
		return nisandaki(p, menzil, false);
	}

	public static LivingEntity nisandaki(LocalPlayer p, double menzil, boolean yalnizSampiyon) {
		Vec3 goz = p.getEyePosition(), bakis = p.getLookAngle(), son = goz.add(bakis.scale(menzil));
		BlockHitResult blok = p.level().clip(new ClipContext(goz, son, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		boolean blokVar = blok.getType() == HitResult.Type.BLOCK;
		double blokUzak = blokVar ? goz.distanceTo(blok.getLocation()) : Double.MAX_VALUE;
		LivingEntity en = null;
		double enIyi = Double.MAX_VALUE;
		AABB alan = p.getBoundingBox().expandTowards(bakis.scale(menzil)).inflate(3);
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, alan,
				x -> x != p && x.isAlive() && !x.isSpectator() && !p.isAlliedTo(x)
						&& (!yalnizSampiyon || SampiyonlarClient.istemciSampiyonMu(x)))) {
			AABB k = e.getBoundingBox();
			boolean yapi = e instanceof Yapi;
			double uz;
			if (k.contains(goz)) uz = 0;
			else {
				Optional<Vec3> v = k.inflate(yapi ? 0.3 : 0.1).clip(goz, son);
				uz = v.map(goz::distanceTo).orElse(Double.MAX_VALUE);
			}
			boolean tasi = yapi && blokVar && yapiTasi(e, blok.getLocation());
			if (tasi) uz = Math.min(uz, blokUzak);
			if (uz == Double.MAX_VALUE || uz > menzil) continue;
			if (uz > blokUzak + 0.3 && !tasi) continue; // duvarın arkasında
			if (uz < enIyi) {
				enIyi = uz;
				en = e;
			}
		}
		return en;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		if (SampiyonlarClient.yalnizSampiyonEtkin() && mc.gui.screen() == null && !mc.player.isSpectator()) {
			// Yalnız şampiyonları hedefle açık: nişangâh çevresinde ince altın/kırmızı çerçeve
			g.outline(cx - 7, cy - 7, 15, 15, 0xE0FF9830);
			g.outline(cx - 8, cy - 8, 17, 17, 0xA0FF4030);
		}
		int sonuc = gosterilen;
		if (sonuc < 0) return;
		boolean bos = sonuc == VurusPayload.MENZIL_DISI || sonuc == VurusPayload.KORUNUYOR;
		long gecen = Util.getMillis() - zaman;
		long sure = bos ? BOS_MS : ISABET_MS;
		if (gecen > sure) {
			gosterilen = -1;
			return;
		}
		float t = gecen / (float) sure;
		float alfa = bos ? (t < 0.6F ? 1 : 1 - (t - 0.6F) / 0.4F) : 1 - t * t;
		int a = Math.max(0, Math.min(255, (int) (alfa * 255))) << 24;
		switch (sonuc) {
			case VurusPayload.ISABET -> isaret(g, cx, cy, 3 + t * 2, 4, a | 0xFFFFFF);
			case VurusPayload.KRITIK -> isaret(g, cx, cy, 3 + t * 3, 6, a | 0xFFC83C);
			case VurusPayload.MENZIL_DISI -> {
				carpi(g, cx, cy, 4, a | 0xFF4040);
				yazi(g, mc, net.minecraft.client.resources.language.I18n.get("sampiyonlar.vurus.menzil_disi"), cx, cy + 10, a | 0xFF6060);
			}
			case VurusPayload.KORUNUYOR -> {
				isaret(g, cx, cy, 4, 3, a | 0xA0A0A0);
				yazi(g, mc, net.minecraft.client.resources.language.I18n.get("sampiyonlar.vurus.korunuyor"), cx, cy + 10, a | 0xC8C8C8);
			}
			default -> {}
		}
	}

	/** Nişangahın dört çaprazında kısa, 2 piksel kalın çizgiler (vuruş işareti). */
	private static void isaret(GuiGraphicsExtractor g, int cx, int cy, float ic, int uzunluk, int renk) {
		int bas = Math.round(ic);
		for (int i = 0; i < uzunluk; i++) {
			int d = bas + i;
			g.fill(cx + d, cy + d, cx + d + 2, cy + d + 2, renk);
			g.fill(cx - d - 2, cy + d, cx - d, cy + d + 2, renk);
			g.fill(cx + d, cy - d - 2, cx + d + 2, cy - d, renk);
			g.fill(cx - d - 2, cy - d - 2, cx - d, cy - d, renk);
		}
	}

	/** Nişangahın üstünde kalın çarpı (kaçan vuruş). */
	private static void carpi(GuiGraphicsExtractor g, int cx, int cy, int r, int renk) {
		for (int d = -r; d <= r; d++) {
			g.fill(cx + d - 1, cy + d - 1, cx + d + 1, cy + d + 1, renk);
			g.fill(cx + d - 1, cy - d - 1, cx + d + 1, cy - d + 1, renk);
		}
	}

	private static void yazi(GuiGraphicsExtractor g, Minecraft mc, String s, int cx, int y, int renk) {
		g.text(mc.font, s, cx - mc.font.width(s) / 2, y, renk, true);
	}
}
