package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: yetenek görseli (istemcideki efekt motoru çizer).
 * @param tur    efekt türü ({@code GorselEfekt.TUR_*})
 * @param stil   görünüm ({@code STIL_*}: şampiyon sınıflarında, ortakları {@code GorselEfekt}'te); istemci renk/doku seçer
 * @param id     efektin kimliği (mermiyi ya da alanı sonradan bitirmek için), yoksa 0
 * @param varlik takip edilen varlığın kimliği, yoksa -1
 * @param sayilar türe göre konum/boyut/süre parametreleri
 * @param sahip  sahiplik bitleri (Ar-Ge 27): {@link #SAHIP_TAKIM} maskesi = efekti çıkaranın takımı ({@link #TAKIM_YOK},
 *               {@link #TAKIM_MAVI}, {@link #TAKIM_KIRMIZI}), {@link #SAHIP_KENDI} = alıcının kendi efekti. Varlık kimliği
 *               taşımaz (sis: sahibin kim olduğu sızmaz, yalnız tarafı; görülmeyen sahibin tarafı alıcı için zaten rakiptir).
 */
public record GorselPayload(int tur, int stil, int id, int varlik, List<Float> sayilar, int sahip) implements CustomPacketPayload {
	public static final Type<GorselPayload> TYPE = new Type<>(Sampiyonlar.id("gorsel"));
	public static final StreamCodec<ByteBuf, GorselPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GorselPayload::tur,
			ByteBufCodecs.VAR_INT, GorselPayload::stil,
			ByteBufCodecs.VAR_INT, GorselPayload::id,
			ByteBufCodecs.VAR_INT, GorselPayload::varlik,
			ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(16)), GorselPayload::sayilar,
			ByteBufCodecs.VAR_INT, GorselPayload::sahip,
			GorselPayload::new);

	public static final int TAKIM_YOK = 0, TAKIM_MAVI = 1, TAKIM_KIRMIZI = 2;
	public static final int SAHIP_TAKIM = 0b11, SAHIP_KENDI = 0b100;

	/** Sahipsiz (nötr: canavar, kule, ortam, yalnız bir oyuncuya giden) görsel. */
	public GorselPayload(int tur, int stil, int id, int varlik, List<Float> sayilar) {
		this(tur, stil, id, varlik, sayilar, TAKIM_YOK);
	}

	/** Sahibin takımı: {@link #TAKIM_YOK}, {@link #TAKIM_MAVI} ya da {@link #TAKIM_KIRMIZI}. */
	public int sahipTakimi() {
		return sahip & SAHIP_TAKIM;
	}

	/** Alıcının kendi efekti mi? */
	public boolean kendi() {
		return (sahip & SAHIP_KENDI) != 0;
	}

	/** Aynı görsel, başka sahiplik bitleriyle. */
	public GorselPayload sahipli(int yeniSahip) {
		return yeniSahip == sahip ? this : new GorselPayload(tur, stil, id, varlik, sayilar, yeniSahip);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
