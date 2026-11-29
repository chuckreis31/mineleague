package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code champion/CubukBilgisi}, değişince): bu oyuncunun gördüğü şampiyonların can çubuğu bilgisi —
 * seviye kutusu ve kaynak çubuğu (LoL; tür ve değer alt paneldekiyle aynı kuraldan: {@code stat/KaynakCubugu}). Liste her seferinde tamdır: listede olmayan şampiyonun bilgisi istemcide silinir.
 * Sisteki / görünmeyen rakip listeye girmez (hile önlemi: değeri istemciye hiç gitmez).
 */
public record CubukPayload(List<Satir> satirlar) implements CustomPacketPayload {
	/**
	 * @param kimlik varlık kimliği @param seviye şampiyon seviyesi @param tur kaynak çubuğunun türü ({@code stat/KaynakCubugu.Tur}
	 * sırası; YOK = çubuk yok) @param kaynak şu anki @param maks en çok
	 */
	public record Satir(int kimlik, int seviye, int tur, int kaynak, int maks) {
		public static final StreamCodec<ByteBuf, Satir> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Satir::kimlik,
				ByteBufCodecs.VAR_INT, Satir::seviye,
				ByteBufCodecs.VAR_INT, Satir::tur,
				ByteBufCodecs.VAR_INT, Satir::kaynak,
				ByteBufCodecs.VAR_INT, Satir::maks,
				Satir::new);
	}

	public static final Type<CubukPayload> TYPE = new Type<>(Sampiyonlar.id("cubuk"));
	public static final StreamCodec<ByteBuf, CubukPayload> CODEC =
			Satir.CODEC.apply(ByteBufCodecs.list(256)).map(CubukPayload::new, CubukPayload::satirlar);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
