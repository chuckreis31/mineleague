package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: maç durumu (HUD için), yarım saniyede bir.
 * @param asama   0 bekleme, 1 seçim, 2 oyun, 3 bitti
 * @param kalanSn seçim ya da bitiş geri sayımı
 * @param takim   0 mavi, 1 kırmızı, -1 maçta değil
 * @param kazanan 0 mavi, 1 kırmızı, -1 yok
 * @param maviNexus nexus canı yüzdesi (0-100)
 */
public record MacPayload(int asama, int kalanSn, int sureSn, int maviSkor, int kirmiziSkor, int hedef, int takim,
		int oldurme, int olum, int asist, int oluSn, int kazanan, int maviNexus, int kirmiziNexus) implements CustomPacketPayload {
	public static final MacPayload BOS = new MacPayload(0, 0, 0, 0, 0, 0, -1, 0, 0, 0, 0, -1, 0, 0);
	public static final Type<MacPayload> TYPE = new Type<>(Sampiyonlar.id("mac"));
	public static final StreamCodec<ByteBuf, MacPayload> CODEC = StreamCodec.of(MacPayload::yaz, MacPayload::oku);

	private static void yaz(ByteBuf b, MacPayload p) {
		for (int v : new int[] {p.asama, p.kalanSn, p.sureSn, p.maviSkor, p.kirmiziSkor, p.hedef, p.takim, p.oldurme, p.olum,
				p.asist, p.oluSn, p.kazanan, p.maviNexus, p.kirmiziNexus}) {
			ByteBufCodecs.VAR_INT.encode(b, v);
		}
	}

	private static MacPayload oku(ByteBuf b) {
		int[] v = new int[14];
		for (int i = 0; i < v.length; i++) v[i] = ByteBufCodecs.VAR_INT.decode(b);
		return new MacPayload(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12], v[13]);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
