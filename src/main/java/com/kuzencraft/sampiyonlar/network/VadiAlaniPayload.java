package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (Ar-Ge 13 §1): etkin Vadi alanı. İstemcide {@code VadiAlani.istemciAyarla}: görüş, sis, minimap, geçitler
 * ve gündüz görünümü "bu nokta Vadi'de mi" sorusunu sunucuyla aynı kutuya sorar. Girişte, dünya değişince ve yerleşim
 * değişince gider ({@code mac.yerlesim.VadiAlaniSunucu}, {@link DegisinceGonder}).
 *
 * @param var   alan var mı (false: eski elle işaretli harita ya da hiç harita yok; Vadi boyutu istemcide yine Vadi sayılır)
 * @param dunya  yerleşimin boyut kimliği
 * @param harita yerleşimin haritası ({@link VadiYerlesimi#harita}; "" = varsayılan): istemci maskeyi o haritadan okur
 */
public record VadiAlaniPayload(boolean var, String dunya, int kx, int ky, int kz, String harita) implements CustomPacketPayload {
	public static final Type<VadiAlaniPayload> TYPE = new Type<>(Sampiyonlar.id("vadi_alani"));
	public static final VadiAlaniPayload YOK = new VadiAlaniPayload(false, "", 0, 0, 0, "");
	public static final StreamCodec<ByteBuf, VadiAlaniPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, VadiAlaniPayload::var,
			ByteBufCodecs.stringUtf8(256), VadiAlaniPayload::dunya,
			ByteBufCodecs.VAR_INT, VadiAlaniPayload::kx,
			ByteBufCodecs.VAR_INT, VadiAlaniPayload::ky,
			ByteBufCodecs.VAR_INT, VadiAlaniPayload::kz,
			ByteBufCodecs.stringUtf8(64), VadiAlaniPayload::harita,
			VadiAlaniPayload::new);

	public static VadiAlaniPayload of(VadiYerlesimi y) {
		return y == null ? YOK : new VadiAlaniPayload(true, y.dunya(), y.kx(), y.ky(), y.kz(), y.harita() == null ? "" : y.harita());
	}

	/** Paketteki yerleşim (yoksa null). */
	public VadiYerlesimi yerlesim() {
		return var ? new VadiYerlesimi(dunya, kx, ky, kz, harita.isEmpty() ? null : harita) : null;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
