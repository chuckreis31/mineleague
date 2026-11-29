package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * 3B modelin <b>görünüş bayrakları</b>: biçim değiştiren yeteneklerin istemciye yalnız görüntü için bildirdiği küçük durum
 * (sancak yere dikili → sırttaki gizli; kalkan yerde → sırttaki gizli). Oyuncu başına tek bir bit alanı, herkese eşitlenir,
 * kaydedilmez; {@link #ayarla} yalnız değişince yazar (ağ trafiği yok). Bit anlamı şampiyonundur: şampiyon sınıfında
 * {@code public static final int BAYRAK_<AD> = n} (0-30) tanımla, istemcide model dosyası
 * {@code k.gizle("parca", Sinif.BAYRAK_AD)} ile bağlar ({@code client/model/ModelKurucu#gizle}).
 * <p>Şampiyon bırakılınca / durum sıfırlanınca ({@link AbilityManager}) bütün bayraklar silinir; şampiyon kendi
 * {@code birakildi}'sinde ayrıca silmek zorunda değil.
 * <p><b>Savaş sisi:</b> Fabric eşitlemesi varlığı <b>takip eden</b> oyunculara gider (takibe başlayınca da gönderilir);
 * hilesiz sis ({@code mixin/EntityTakipMixin} → {@code Sis.istemcidenGizle}) sisteki rakibi takip listesinden çıkardığı için
 * bayrak yalnız oyuncuyu görebilenlere ulaşır, sisten çıkınca güncel hâli gelir. Ek süzme gerekmez.
 */
public final class ModelBayraklari {
	private ModelBayraklari() {}

	/** Bit alanı; 0 iken ek yoktur (eşitlenecek bir şey yok). */
	public static final AttachmentType<Integer> BAYRAKLAR = AttachmentRegistry.<Integer>builder()
			.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
			.buildAndRegister(Sampiyonlar.id("model_bayraklari"));

	/** Bayrağı aç / kapat; değişmediyse hiçbir şey yazmaz (her tick çağrılabilir). @param bit 0-30 */
	public static void ayarla(Player p, int bit, boolean acik) {
		if (bit < 0 || bit > 30) throw new IllegalArgumentException("görünüş bayrağı 0-30 olmalı: " + bit);
		int eski = deger(p);
		int yeni = acik ? eski | (1 << bit) : eski & ~(1 << bit);
		if (yeni == eski) return;
		if (yeni == 0) p.removeAttached(BAYRAKLAR);
		else p.setAttached(BAYRAKLAR, yeni);
	}

	/** Bütün bayrakları siler (şampiyon bırakıldı, durum sıfırlandı). */
	public static void temizle(Player p) {
		if (p.hasAttached(BAYRAKLAR)) p.removeAttached(BAYRAKLAR);
	}

	/** Varlığın bit alanı (istemcide de okunur; yoksa 0). */
	public static int deger(Entity e) {
		Integer d = e.getAttached(BAYRAKLAR);
		return d == null ? 0 : d;
	}

	public static boolean acik(Entity e, int bit) {
		return (deger(e) & (1 << bit)) != 0;
	}
}
