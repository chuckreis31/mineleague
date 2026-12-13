package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Vadi haritasının korunması: Vadi alanında ({@link VadiAlani}: Vadi boyutunun tamamı ya da gerçek dünyaya yerleştirilmiş
 * Vadi'nin alan kutusu, sütunun tamamı) oyuncular blok kıramaz, koyamaz, kova dökemez, bloklarla
 * etkileşemez (kapı, sandık, kazan, düğme...). Maç içinde de dışında da geçerli. Yalnız yaratıcı moddaki yetkili (op) kişiler
 * haritayı düzenleyebilir (onların değişiklikleri de bir sonraki maç başında {@link HaritaOnarim} ile pakete döner).
 * <p>
 * Oyuncu dışı kaynaklar mixin'lerle kapalı: patlamalar blok kırmaz/ateş yakmaz ({@code HaritaPatlamaMixin}), ateş yayılmaz
 * ({@code HaritaAtesMixin}), mermiler blokla etkileşmez (TNT, saksı, kamp ateşi; {@code HaritaMermiMixin}).
 * Modun kendi geçici blokları (yapı yıkımı, ejderha bölgesi) doğrudan {@code setBlock} kullanır, korumaya takılmaz.
 */
public final class HaritaKoruma {
	/** Blok kullanma olayında son aşama: başka modül (ör. {@link KimyaBitkileri}) işlerse koruma araya girmez. */
	private static final Identifier SON_ASAMA = Sampiyonlar.id("harita_koruma");

	private static final java.util.Map<java.util.UUID, Long> SON_UYARI = new java.util.HashMap<>();

	private HaritaKoruma() {}

	public static void init() {
		PlayerBlockBreakEvents.BEFORE.register((level, oyuncu, pos, durum, varlik) -> {
			if (!engelli(oyuncu, level, pos)) return true;
			uyar(oyuncu);
			return false;
		});
		UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, SON_ASAMA);
		UseBlockCallback.EVENT.register(SON_ASAMA, (oyuncu, level, el, isabet) -> {
			BlockPos pos = isabet.getBlockPos();
			if (!engelli(oyuncu, level, pos) && !engelli(oyuncu, level, pos.relative(isabet.getDirection()))) return InteractionResult.PASS;
			uyar(oyuncu);
			return InteractionResult.FAIL;
		});
		// Kova (havaya bakarak dökülür) ve suya konan bloklar (nilüfer): blok kullanma olayına girmezler
		UseItemCallback.EVENT.register((oyuncu, level, el) -> {
			Item item = oyuncu.getItemInHand(el).getItem();
			if (!(item instanceof BucketItem || item instanceof BlockItem) || !hedefEngelli(oyuncu, level)) return InteractionResult.PASS;
			uyar(oyuncu);
			return InteractionResult.FAIL;
		});
	}

	/** Bu seviyenin tamamı korunuyor mu? (Vadi boyutu: hazır harita ve çevresi.) */
	public static boolean korunur(Level level) {
		return level instanceof ServerLevel && VadiAlani.ayriBoyut(level);
	}

	/**
	 * Bu blok korunuyor mu? Vadi boyutunda hep; gerçek dünyaya yerleştirilmiş Vadi'de alan kutusunun sütunlarında (haritanın
	 * üstüne de yapı kurulmasın), alanın dışında dünya olduğu gibi.
	 */
	public static boolean korunur(Level level, BlockPos pos) {
		return level instanceof ServerLevel && VadiAlani.yatayIcinde(level, pos.getX() + 0.5, pos.getZ() + 0.5);
	}

	/** Bu dünyada korunan bir alan var mı (patlama listesini süzmeye değer mi)? */
	public static boolean alanVar(Level level) {
		return level instanceof ServerLevel && VadiAlani.dunyasi(level);
	}

	/** Haritayı düzenleyebilir mi: yaratıcı moddaki yetkili (op). */
	public static boolean serbest(Player p) {
		return p instanceof ServerPlayer sp && sp.gameMode() == GameType.CREATIVE
				&& Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(sp.createCommandSourceStack());
	}

	/** Bu oyuncu bu bloğu değiştiremez mi? (İstemci tarafında hep false: karar sunucunun.) */
	public static boolean engelli(Player p, Level level, BlockPos pos) {
		return korunur(level, pos) && !serbest(p);
	}

	/**
	 * Kova/blok eşyası havaya bakarak kullanılırken: oyuncunun yeri ya da baktığı blok (ve önündeki komşusu) alanda mı? Alanın
	 * dışında durup içeriye su/lav dökmek de engellenir (gerçek dünyaya kurulmuş Vadi; güvenlik incelemesi).
	 */
	private static boolean hedefEngelli(Player p, Level level) {
		if (engelli(p, level, p.blockPosition())) return true;
		net.minecraft.world.phys.Vec3 goz = p.getEyePosition();
		net.minecraft.world.phys.Vec3 uc = goz.add(p.getViewVector(1f).scale(p.blockInteractionRange()));
		// Eşyanın kendi izleme modu farklı olabilir (dolu kova sıvının içinden geçer, boş kova/nilüfer kaynağa takılır): üçünü de dene
		for (net.minecraft.world.level.ClipContext.Fluid mod : net.minecraft.world.level.ClipContext.Fluid.values()) {
			net.minecraft.world.phys.BlockHitResult b = level.clip(new net.minecraft.world.level.ClipContext(goz, uc,
					net.minecraft.world.level.ClipContext.Block.OUTLINE, mod, p));
			if (b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
					&& (engelli(p, level, b.getBlockPos()) || engelli(p, level, b.getBlockPos().relative(b.getDirection())))) {
				return true;
			}
		}
		return false;
	}

	private static void uyar(Player p) {
		if (!(p instanceof ServerPlayer sp)) return;
		// Basılı tutunca her tick yazmasın
		long simdi = sp.level().getGameTime();
		Long son = SON_UYARI.get(sp.getUUID());
		if (son != null && simdi - son >= 0 && simdi - son < 40) return;
		SON_UYARI.put(sp.getUUID(), simdi);
		sp.sendOverlayMessage(Component.translatable(HaritaTanimi.alandaki(sp.level().getServer()).metin("sampiyonlar.koruma.yasak")).withStyle(ChatFormatting.RED));
	}

	static { MacDurumu.sunucuDurunca("HaritaKoruma", SON_UYARI::clear); } // sıfırlama defteri: oyun saatine göre: yeni dünyada uyarı susmasın
}
