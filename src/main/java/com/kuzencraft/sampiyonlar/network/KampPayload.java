package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (maçta, yalnız değişince): minimapteki orman ve epik kampları, takımın <b>bildiği</b> durumlarıyla
 * ({@code mac.KampBilgisi}: sisteki kampın durumu görüldüğü son hâlinde kalır). Kamp başına 5 bayt civarı.
 */
public record KampPayload(List<Kamp> kamplar) implements CustomPacketPayload {
	public static final Type<KampPayload> TYPE = new Type<>(Sampiyonlar.id("kamplar"));
	public static final KampPayload BOS = new KampPayload(List.of());

	/** Kamp türü: sıradan orman kampı (sarı nokta), mavi / kırmızı güçlendirme, ejderha çukuru, Baron çukuru. */
	public static final byte KAMP = 0, MAVI_GUC = 1, KIRMIZI_GUC = 2, EJDER = 3, BARON = 4;
	/**
	 * Gözetleme noktası ({@code mac.Gozetleme}): tarafsız, alıcının takımında, rakipte (alıcının bildiği son hâl). Bu türlerde
	 * {@code canli} = nokta açıldı mı (maçın başında kapalı).
	 */
	public static final byte GOZETLEME = 5, GOZETLEME_DOST = 6, GOZETLEME_RAKIP = 7;

	public static boolean gozetleme(byte tur) {
		return tur >= GOZETLEME && tur <= GOZETLEME_RAKIP;
	}

	/**
	 * @param tur   {@link #KAMP}, {@link #MAVI_GUC}, {@link #KIRMIZI_GUC}, {@link #EJDER}, {@link #BARON}
	 * @param x     merkez (blok)
	 * @param z     merkez (blok)
	 * @param canli takımın bildiğine göre canavarlar kampta mı
	 */
	public record Kamp(byte tur, int x, int z, boolean canli) {}

	public static final StreamCodec<ByteBuf, KampPayload> CODEC = StreamCodec.of(KampPayload::yaz, KampPayload::oku);

	private static void yaz(ByteBuf b, KampPayload p) {
		VarInt.write(b, p.kamplar.size());
		for (Kamp k : p.kamplar) {
			b.writeByte(k.tur << 1 | (k.canli ? 1 : 0));
			b.writeInt(k.x); // int: gerçek dünyaya yerleştirilmiş Vadi ±32767 dışında olabilir
			b.writeInt(k.z);
		}
	}

	private static KampPayload oku(ByteBuf b) {
		int n = VarInt.read(b);
		List<Kamp> l = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			int ilk = b.readUnsignedByte();
			l.add(new Kamp((byte) (ilk >> 1), b.readInt(), b.readInt(), (ilk & 1) == 1));
		}
		return new KampPayload(l);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
