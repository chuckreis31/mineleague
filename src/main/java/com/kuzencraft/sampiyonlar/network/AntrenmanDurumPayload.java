package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sunucu → istemci: Antrenman aracı paneli durumu ve yetki bilgisi (B14). */
public record AntrenmanDurumPayload(boolean yetkili, boolean ekranAc, boolean minyonKapali, boolean kuleKapali,
		int sureSn, int seviye, int azamiSeviye) implements CustomPacketPayload {
	public static final AntrenmanDurumPayload BOS = new AntrenmanDurumPayload(false, false, false, false, 0, 1, 18);
	public static final Type<AntrenmanDurumPayload> TYPE = new Type<>(Sampiyonlar.id("antrenman_durum"));
	public static final StreamCodec<ByteBuf, AntrenmanDurumPayload> CODEC = StreamCodec.of(
			(b, p) -> {
				ByteBufCodecs.BOOL.encode(b, p.yetkili);
				ByteBufCodecs.BOOL.encode(b, p.ekranAc);
				ByteBufCodecs.BOOL.encode(b, p.minyonKapali);
				ByteBufCodecs.BOOL.encode(b, p.kuleKapali);
				ByteBufCodecs.VAR_INT.encode(b, p.sureSn);
				ByteBufCodecs.VAR_INT.encode(b, p.seviye);
				ByteBufCodecs.VAR_INT.encode(b, p.azamiSeviye);
			},
			b -> new AntrenmanDurumPayload(
					ByteBufCodecs.BOOL.decode(b),
					ByteBufCodecs.BOOL.decode(b),
					ByteBufCodecs.BOOL.decode(b),
					ByteBufCodecs.BOOL.decode(b),
					ByteBufCodecs.VAR_INT.decode(b),
					ByteBufCodecs.VAR_INT.decode(b),
					ByteBufCodecs.VAR_INT.decode(b)));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
