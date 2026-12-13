package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (Ar-Ge 26 aşama 4d): büyü seçiminin geçerli olduğu maç modu ({@code mac/AramBuyuleri.secimModu()}: maç
 * sürüyorsa etkin mod, yoksa bir sonraki maçınki; {@code mac/MacModu} kimliği). İstemcide büyü seçim ekranı bu moda uymayan
 * büyüleri listelemez. {@code DegisinceGonder} ile yalnız değişince.
 */
public record MacModuPayload(String mod) implements CustomPacketPayload {
	public static final MacModuPayload KLASIK = new MacModuPayload("klasik");
	public static final Type<MacModuPayload> TYPE = new Type<>(Sampiyonlar.id("mac_modu"));
	public static final StreamCodec<ByteBuf, MacModuPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(16), MacModuPayload::mod, MacModuPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
