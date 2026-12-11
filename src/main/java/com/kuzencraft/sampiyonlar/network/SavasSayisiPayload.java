package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code stat/SavasSayilari}, tick sonunda toplu): uçan savaş sayıları (Ar-Ge 23 A4). Yalnız hasarı
 * veren (hedefi görüyorsa) ve alan / iyileşen oyuncuya gider.
 */
public record SavasSayisiPayload(List<Olay> olaylar) implements CustomPacketPayload {
	public static final int FIZIKSEL = 0, BUYU = 1, GERCEK = 2, IYILESME = 3;

	/**
	 * @param hedef varlık kimliği @param tur yukarıdaki türler @param miktar LoL canı (yuvarlanmış) @param aldim true: bu
	 * oyuncunun aldığı hasar (kendi üstünde, kırmızımsı)
	 */
	public record Olay(int hedef, int tur, int miktar, boolean aldim, float x, float y, float z) {
		public static final StreamCodec<ByteBuf, Olay> CODEC = new StreamCodec<>() {
			@Override
			public Olay decode(ByteBuf b) {
				return new Olay(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), ByteBufCodecs.VAR_INT.decode(b), b.readBoolean(),
						b.readFloat(), b.readFloat(), b.readFloat());
			}

			@Override
			public void encode(ByteBuf b, Olay o) {
				ByteBufCodecs.VAR_INT.encode(b, o.hedef);
				b.writeByte(o.tur);
				ByteBufCodecs.VAR_INT.encode(b, o.miktar);
				b.writeBoolean(o.aldim);
				b.writeFloat(o.x);
				b.writeFloat(o.y);
				b.writeFloat(o.z);
			}
		};
	}

	public static final Type<SavasSayisiPayload> TYPE = new Type<>(Sampiyonlar.id("savas_sayisi"));
	public static final StreamCodec<ByteBuf, SavasSayisiPayload> CODEC =
			Olay.CODEC.apply(ByteBufCodecs.list(256)).map(SavasSayisiPayload::new, SavasSayisiPayload::olaylar);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
