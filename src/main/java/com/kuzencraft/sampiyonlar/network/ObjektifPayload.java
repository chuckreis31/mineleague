package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: epik objektiflerin doğma zamanları ve takımların aldıkları ejderhalar (LoL'deki gibi herkese açık
 * bilgi; canavarın konumu/canı buradan geçmez, o sis kuralına uyar). Zamanlar <b>mutlak oyun saniyesi</b>: sayaç istemcide
 * {@code MacHud.durum.sureSn()}'den hesaplanır, paket yalnız olay olunca değişir ({@code DegisinceGonder}).
 */
public record ObjektifPayload(List<Obj> objektifler, List<Takim> takimlar) implements CustomPacketPayload {
	public static final ObjektifPayload BOS = new ObjektifPayload(List.of(), List.of());
	public static final Type<ObjektifPayload> TYPE = new Type<>(Sampiyonlar.id("objektif"));
	public static final StreamCodec<ByteBuf, ObjektifPayload> CODEC = StreamCodec.of(ObjektifPayload::yaz, ObjektifPayload::oku);

	/** Objektif türleri: "ejder:tür", "kadim", "baron", "larva", "gozcu". */
	public static final String EJDER = "ejder:", KADIM = "kadim", BARON = "baron", LARVA = "larva", GOZCU = "gozcu";

	/**
	 * @param tur      objektif türü
	 * @param canli    şu an ayakta (sayaç yok)
	 * @param dogmaSn  doğacağı oyun saniyesi (canlıysa 0)
	 */
	public record Obj(String tur, boolean canli, int dogmaSn) {}

	/**
	 * @param ejderler    takımın aldığı ejderhalar, alınma sırasıyla (tür kimliği)
	 * @param ruh         ejderha ruhu türü ("" = yok)
	 * @param kadimBitis  Ejderha Yönü'nün biteceği oyun saniyesi (0 = sürmüyor)
	 * @param baronBitis  Baron Eli'nin biteceği oyun saniyesi (0 = sürmüyor)
	 */
	public record Takim(List<String> ejderler, String ruh, int kadimBitis, int baronBitis) {
		public static final Takim BOS = new Takim(List.of(), "", 0, 0);
	}

	/** Takım 0 mavi, 1 kırmızı; liste kısaysa boş sayılır. */
	public Takim takim(int i) {
		return i >= 0 && i < takimlar.size() ? takimlar.get(i) : Takim.BOS;
	}

	private static void yaz(ByteBuf b, ObjektifPayload p) {
		ByteBufCodecs.VAR_INT.encode(b, p.objektifler.size());
		for (Obj o : p.objektifler) {
			ByteBufCodecs.STRING_UTF8.encode(b, o.tur);
			ByteBufCodecs.BOOL.encode(b, o.canli);
			ByteBufCodecs.VAR_INT.encode(b, o.dogmaSn);
		}
		ByteBufCodecs.VAR_INT.encode(b, p.takimlar.size());
		for (Takim t : p.takimlar) {
			ByteBufCodecs.VAR_INT.encode(b, t.ejderler.size());
			for (String e : t.ejderler) ByteBufCodecs.STRING_UTF8.encode(b, e);
			ByteBufCodecs.STRING_UTF8.encode(b, t.ruh);
			ByteBufCodecs.VAR_INT.encode(b, t.kadimBitis);
			ByteBufCodecs.VAR_INT.encode(b, t.baronBitis);
		}
	}

	private static ObjektifPayload oku(ByteBuf b) {
		int n = ByteBufCodecs.VAR_INT.decode(b);
		List<Obj> o = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			String tur = ByteBufCodecs.STRING_UTF8.decode(b);
			boolean canli = ByteBufCodecs.BOOL.decode(b);
			o.add(new Obj(tur, canli, ByteBufCodecs.VAR_INT.decode(b)));
		}
		int m = ByteBufCodecs.VAR_INT.decode(b);
		List<Takim> t = new ArrayList<>(m);
		for (int i = 0; i < m; i++) {
			int k = ByteBufCodecs.VAR_INT.decode(b);
			List<String> e = new ArrayList<>(k);
			for (int j = 0; j < k; j++) e.add(ByteBufCodecs.STRING_UTF8.decode(b));
			String ruh = ByteBufCodecs.STRING_UTF8.decode(b);
			int kadim = ByteBufCodecs.VAR_INT.decode(b);
			t.add(new Takim(e, ruh, kadim, ByteBufCodecs.VAR_INT.decode(b)));
		}
		return new ObjektifPayload(o, t);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
