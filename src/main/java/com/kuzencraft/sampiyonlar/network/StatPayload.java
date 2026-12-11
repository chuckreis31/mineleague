package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: şampiyonun LoL istatistikleri (can/mana barı, seviye, yetenek dereceleri ve mana bedelleri).
 * @param kaynak kaynak çubuğunun türü ({@code stat/KaynakCubugu.Tur} sırası); mana/maxMana o çubuğun değerleri
 * @param saldiriHizi ×100 (0.65 → 65)
 * @param halkaMenzili otomatik saldırı menzili halkasının yarıçapı, blok ×100 ({@code OtomatikSaldiri.halkaMenzili})
 * @param canYenilenme saniyelik can yenilenmesi ×10 (Ar-Ge 23 A8; çubuğun sağ ucunda)
 * @param kaynakYenilenme saniyelik kaynak (mana/enerji) yenilenmesi ×10; yenilenmeyen kaynakta 0
 * @param pasifKalan şampiyon pasifinin kalan beklemesi (tick; Ar-Ge 23 A7, {@code Champion.pasifBeklemesi})
 * @param pasifToplam pasifin toplam beklemesi (tick)
 */
public record StatPayload(int seviye, int tp, int tpGerekli, int puan, int mana, int maxMana, int kaynak, List<Integer> derece,
		List<Integer> manaBedeli, int ad, int ap, int zirh, int buyuDirenci, int saldiriHizi, int hareketHizi, int menzil,
		int halkaMenzili, int canYenilenme, int kaynakYenilenme, int pasifKalan, int pasifToplam)
		implements CustomPacketPayload {
	public static final StatPayload BOS = new StatPayload(0, 0, 0, 0, 0, 0, 0, List.of(0, 0, 0, 0), List.of(0, 0, 0, 0), 0, 0, 0, 0, 0, 0, 0, 0,
			0, 0, 0, 0);
	public static final Type<StatPayload> TYPE = new Type<>(Sampiyonlar.id("stat"));
	public static final StreamCodec<ByteBuf, StatPayload> CODEC = StreamCodec.of(StatPayload::yaz, StatPayload::oku);

	private static void yaz(ByteBuf b, StatPayload p) {
		for (int v : new int[] {p.seviye, p.tp, p.tpGerekli, p.puan, p.mana, p.maxMana, p.kaynak, p.ad, p.ap, p.zirh, p.buyuDirenci,
				p.saldiriHizi, p.hareketHizi, p.menzil, p.halkaMenzili, p.canYenilenme, p.kaynakYenilenme, p.pasifKalan, p.pasifToplam}) {
			ByteBufCodecs.VAR_INT.encode(b, v);
		}
		for (int i = 0; i < 4; i++) {
			ByteBufCodecs.VAR_INT.encode(b, p.derece.get(i));
			ByteBufCodecs.VAR_INT.encode(b, p.manaBedeli.get(i));
		}
	}

	private static StatPayload oku(ByteBuf b) {
		int[] v = new int[19];
		for (int i = 0; i < v.length; i++) v[i] = ByteBufCodecs.VAR_INT.decode(b);
		List<Integer> derece = new ArrayList<>(4), bedel = new ArrayList<>(4);
		for (int i = 0; i < 4; i++) {
			derece.add(ByteBufCodecs.VAR_INT.decode(b));
			bedel.add(ByteBufCodecs.VAR_INT.decode(b));
		}
		return new StatPayload(v[0], v[1], v[2], v[3], v[4], v[5], v[6], derece, bedel, v[7], v[8], v[9], v[10], v[11], v[12], v[13], v[14], v[15], v[16], v[17],
				v[18]);
	}

	/** Menzil halkasının yarıçapı (blok). */
	public double halkaBlok() {
		return halkaMenzili / 100.0;
	}

	/** Şampiyon seçili ve istatistikler geldi mi? */
	public boolean aktif() {
		return seviye > 0;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
