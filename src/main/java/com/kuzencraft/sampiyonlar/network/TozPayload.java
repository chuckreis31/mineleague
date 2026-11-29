package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (tick başına en çok bir tane): takım renkli toz parçacıkları ({@code champion.Takimlar.tozGoreli}:
 * minyon/kule mermisi izi, geri çağırma halkası) toplu hâlde. Eskiden her nokta oyuncu başına ayrı vanilla parçacık paketiydi
 * (~60 bayt; Ar-Ge 3: oyuncu başına trafiğin %69'u). Şimdi nokta başına 7 bayt: stil sırası + oyuncunun bloğuna göre
 * 1/256 blokluk kayma. Renk istemcide {@code TakimRengi} kuralıyla seçilir (herkes kendi takımını mavi görür).
 *
 * @param ox, oy, oz kaymaların başlangıcı (alanın bloğu)
 * @param stiller    bu pakette kullanılan stiller
 * @param noktalar   noktalar
 */
public record TozPayload(int ox, int oy, int oz, List<Stil> stiller, List<Nokta> noktalar) implements CustomPacketPayload {
	public static final Type<TozPayload> TYPE = new Type<>(Sampiyonlar.id("toz"));

	/** Kayma çözünürlüğü: 1/256 blok (short ile ±128 blok; vanilla parçacık menzili 32). */
	public static final float KAYMA = 256F;

	/**
	 * Bir toz çeşidi: vanilla {@code sendParticles(dust, x, y, z, adet, dx, dy, dz, 0)} ile aynı anlam.
	 * @param mavi      parçacığın takımı mavi taraf mı (istemci dost/rakip rengini buna göre seçer)
	 * @param dostRenk  bakana dostsa RGB
	 * @param rakipRenk bakana rakipse RGB
	 * @param boyut     toz boyutu (1/20 adımla gider, en çok 12,75)
	 * @param adet      0-127 (0 = tek parçacık, saçılmasız; vanilla gibi)
	 * @param dx        Gauss saçılması (1/100 adımla gider, en çok 2,55)
	 */
	public record Stil(boolean mavi, int dostRenk, int rakipRenk, float boyut, int adet, float dx, float dy, float dz) {
		/** Ağda gideceği hâline yuvarlanmış kopya (sunucuda aynı stilleri birleştirmek için). */
		public Stil yuvarla() {
			return new Stil(mavi, dostRenk & 0xFFFFFF, rakipRenk & 0xFFFFFF, bayt(boyut, 20) / 20F, Math.clamp(adet, 0, 127),
					bayt(dx, 100) / 100F, bayt(dy, 100) / 100F, bayt(dz, 100) / 100F);
		}
	}

	/** @param stil stiller listesindeki sıra; x/y/z başlangıca göre 1/256 blok */
	public record Nokta(int stil, short x, short y, short z) {}

	private static int bayt(float f, int olcek) {
		return Math.clamp(Math.round(f * olcek), 0, 255);
	}

	public static final StreamCodec<ByteBuf, TozPayload> CODEC = StreamCodec.of(TozPayload::yaz, TozPayload::oku);

	private static void yaz(ByteBuf b, TozPayload p) {
		VarInt.write(b, p.ox);
		VarInt.write(b, p.oy);
		VarInt.write(b, p.oz);
		VarInt.write(b, p.stiller.size());
		for (Stil s : p.stiller) {
			b.writeByte((s.mavi ? 0x80 : 0) | Math.clamp(s.adet, 0, 127));
			b.writeMedium(s.dostRenk);
			b.writeMedium(s.rakipRenk);
			b.writeByte(bayt(s.boyut, 20));
			b.writeByte(bayt(s.dx, 100));
			b.writeByte(bayt(s.dy, 100));
			b.writeByte(bayt(s.dz, 100));
		}
		VarInt.write(b, p.noktalar.size());
		for (Nokta n : p.noktalar) {
			VarInt.write(b, n.stil);
			b.writeShort(n.x);
			b.writeShort(n.y);
			b.writeShort(n.z);
		}
	}

	private static TozPayload oku(ByteBuf b) {
		int ox = VarInt.read(b), oy = VarInt.read(b), oz = VarInt.read(b);
		int ns = VarInt.read(b);
		if (ns > 256) throw new IllegalArgumentException("toz: stil sayisi " + ns);
		List<Stil> stiller = new ArrayList<>(ns);
		for (int i = 0; i < ns; i++) {
			int ilk = b.readUnsignedByte();
			int dost = b.readUnsignedMedium(), rakip = b.readUnsignedMedium();
			float boyut = b.readUnsignedByte() / 20F;
			float dx = b.readUnsignedByte() / 100F, dy = b.readUnsignedByte() / 100F, dz = b.readUnsignedByte() / 100F;
			stiller.add(new Stil((ilk & 0x80) != 0, dost, rakip, boyut, ilk & 0x7F, dx, dy, dz));
		}
		int nn = VarInt.read(b);
		if (nn > 8192) throw new IllegalArgumentException("toz: nokta sayisi " + nn);
		List<Nokta> noktalar = new ArrayList<>(nn);
		for (int i = 0; i < nn; i++) {
			int s = VarInt.read(b);
			if (s < 0 || s >= ns) throw new IllegalArgumentException("toz: stil " + s);
			noktalar.add(new Nokta(s, b.readShort(), b.readShort(), b.readShort()));
		}
		return new TozPayload(ox, oy, oz, stiller, noktalar);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
