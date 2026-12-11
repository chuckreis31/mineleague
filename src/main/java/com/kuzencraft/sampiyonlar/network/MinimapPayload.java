package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (maçta, yarım saniyede bir): minimap birimleri. Dostlar her zaman, düşmanlar yalnızca takımın görüş
 * alanındaysa gelir. {@code doku}: minimap zemini — {@link #DOKU_YOK}, {@link #DOKU_INDIRILEN} (hazır Vadi haritası, VadiHaritasi;
 * dokusu minimap.png) ya da {@link #DOKU_URETILEN} (modun kurduğu harita, {@code VadiUretici}). {@code harita}: hazır haritanın
 * kimliği ({@code HaritaTanimi.al}; "" = varsayılan harita), yalnız {@link #DOKU_INDIRILEN}'de tele yazılır (Ar-Ge 26 §2).
 */
public record MinimapPayload(byte doku, String harita, List<Birim> birimler) implements CustomPacketPayload {
	public static final Type<MinimapPayload> TYPE = new Type<>(Sampiyonlar.id("minimap"));
	public static final MinimapPayload BOS = new MinimapPayload((byte) 0, List.of());

	public MinimapPayload(byte doku, List<Birim> birimler) {
		this(doku, "", birimler);
	}

	public static final byte DOKU_YOK = 0, DOKU_INDIRILEN = 1, DOKU_URETILEN = 2;

	public static final byte SAMPIYON = 0, MINYON = 1, KULE = 2, INHIBITOR = 3, NEXUS = 4, TOTEM = 5;

	/** Kule, inhibitör ya da nexus mu (her iki takıma da her zaman görünür)? */
	public static boolean yapi(byte tur) {
		return tur >= KULE && tur <= NEXUS;
	}

	/**
	 * @param tur      {@link #SAMPIYON}, {@link #MINYON}, {@link #KULE}, {@link #INHIBITOR}, {@link #NEXUS}, {@link #TOTEM}
	 * @param takim    0 mavi, 1 kırmızı
	 * @param id       varlık kimliği (kendini bulmak için)
	 * @param sampiyon şampiyon kimliği (portre); totemde "gizli" ya da "kontrol"; diğerlerinde ""
	 * @param can      can yüzdesi 0-100
	 * @param ulti     ultinin kalan saniyesi: 0 hazır, -1 bilinmiyor (düşman), -2 öğrenilmedi, -3 ölü
	 * @param dogma    ölü şampiyonun yeniden doğmasına kalan saniye (yalnız {@code ulti == -3}; LoL'de rakibin de görünür)
	 */
	public record Birim(byte tur, byte takim, int id, float x, float z, String sampiyon, byte can, short ulti, String rol, int dogma) {
		public Birim(byte tur, byte takim, int id, float x, float z, String sampiyon, byte can, short ulti, String rol) {
			this(tur, takim, id, x, z, sampiyon, can, ulti, rol, 0);
		}

		/** Ölü şampiyon (yeniden doğma sayacı bekliyor). */
		public boolean olu() {
			return tur == SAMPIYON && ulti == -3;
		}
	}

	public static final StreamCodec<ByteBuf, MinimapPayload> CODEC = StreamCodec.of(MinimapPayload::yaz, MinimapPayload::oku);

	/**
	 * Konum hassasiyeti: 1/8 blok (minimapte bir pikselin çok altında). Tel biçimi sıkı (PerformansTest: minimap, oyuncu başına
	 * giden baytın ~%18'iydi): tür+takım tek bayt, kimlik ve konum VarInt; şampiyon adı/ulti/rol yalnız şampiyonda, ad totemde.
	 */
	private static final float KONUM_ADIM = 8;

	private static void yaz(ByteBuf b, MinimapPayload p) {
		b.writeByte(p.doku);
		if (p.doku == DOKU_INDIRILEN) ByteBufCodecs.STRING_UTF8.encode(b, p.harita);
		VarInt.write(b, p.birimler.size());
		for (Birim u : p.birimler) {
			b.writeByte(u.tur << 1 | u.takim & 1);
			VarInt.write(b, u.id);
			VarInt.write(b, zigzag(Math.round(u.x * KONUM_ADIM)));
			VarInt.write(b, zigzag(Math.round(u.z * KONUM_ADIM)));
			b.writeByte(u.can);
			if (u.tur == SAMPIYON || u.tur == TOTEM) ByteBufCodecs.STRING_UTF8.encode(b, u.sampiyon);
			if (u.tur == SAMPIYON) {
				b.writeShort(u.ulti);
				ByteBufCodecs.STRING_UTF8.encode(b, u.rol);
				if (u.ulti == -3) VarInt.write(b, u.dogma);
			}
		}
	}

	private static MinimapPayload oku(ByteBuf b) {
		byte doku = b.readByte();
		String harita = doku == DOKU_INDIRILEN ? ByteBufCodecs.STRING_UTF8.decode(b) : "";
		int n = VarInt.read(b);
		List<Birim> l = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			int ilk = b.readUnsignedByte();
			byte tur = (byte) (ilk >> 1), takim = (byte) (ilk & 1);
			int id = VarInt.read(b);
			float x = zagzig(VarInt.read(b)) / KONUM_ADIM, z = zagzig(VarInt.read(b)) / KONUM_ADIM;
			byte can = b.readByte();
			String sampiyon = tur == SAMPIYON || tur == TOTEM ? ByteBufCodecs.STRING_UTF8.decode(b) : "";
			short ulti = tur == SAMPIYON ? b.readShort() : -1;
			String rol = tur == SAMPIYON ? ByteBufCodecs.STRING_UTF8.decode(b) : "";
			int dogma = tur == SAMPIYON && ulti == -3 ? VarInt.read(b) : 0;
			l.add(new Birim(tur, takim, id, x, z, sampiyon, can, ulti, rol, dogma));
		}
		return new MinimapPayload(doku, harita, l);
	}

	private static int zigzag(int v) {
		return v << 1 ^ v >> 31;
	}

	private static int zagzig(int v) {
		return v >>> 1 ^ -(v & 1);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
