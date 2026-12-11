package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (Parti 21, {@code champion/Donusum}): dönüşümlü şampiyonun şu anki formu (0/1) ve öbür formun Q W E
 * beklemeleri (kalan / tam, tick). {@code sampiyon} paketin hangi şampiyona ait olduğu: istemci başka şampiyondaysa yok sayar.
 */
public record DonusumPayload(String sampiyon, int form, List<Integer> sayaclar, List<Integer> maksSayaclar) implements CustomPacketPayload {
	public static final Type<DonusumPayload> TYPE = new Type<>(Sampiyonlar.id("donusum"));
	public static final StreamCodec<ByteBuf, DonusumPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, DonusumPayload::sampiyon,
			ByteBufCodecs.VAR_INT, DonusumPayload::form,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(3)), DonusumPayload::sayaclar,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(3)), DonusumPayload::maksSayaclar,
			DonusumPayload::new);

	public static final DonusumPayload BOS = new DonusumPayload("", 0, List.of(0, 0, 0), List.of(0, 0, 0));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
