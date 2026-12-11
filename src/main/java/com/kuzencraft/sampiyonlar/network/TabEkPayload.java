package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code mac/TabEkBilgisi}, değişince): Tab tablosunun ekleri (Ar-Ge 23 A10, LoL): her oyuncunun ana rünü
 * ve ikincil ağacı, başlıkta takım başına yıkılan kule ve Hiçlik Larvası sayısı. LoL'de bunların hepsi herkese açıktır
 * (rün seçimi yükleme ekranında, kule/larva duyuruyla görünür); sisteki rakibin güncel durumunu taşımaz.
 * @param runler oyuncu adı → rünler ({@code TabloPayload.Satir.ad} ile eşleşir)
 * @param kule [0] mavi, [1] kırmızı takımın yıktığı kule
 * @param larva [0] mavi, [1] kırmızı takımın Hiçlik Larvası yükü
 */
public record TabEkPayload(List<Run> runler, List<Integer> kule, List<Integer> larva) implements CustomPacketPayload {
	public record Run(String ad, String ana, String agac) {
		public static final StreamCodec<ByteBuf, Run> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Run::ad,
				ByteBufCodecs.STRING_UTF8, Run::ana, ByteBufCodecs.STRING_UTF8, Run::agac, Run::new);
	}

	public static final TabEkPayload BOS = new TabEkPayload(List.of(), List.of(0, 0), List.of(0, 0));
	public static final Type<TabEkPayload> TYPE = new Type<>(Sampiyonlar.id("tab_ek"));
	public static final StreamCodec<ByteBuf, TabEkPayload> CODEC = StreamCodec.composite(
			Run.CODEC.apply(ByteBufCodecs.list(32)), TabEkPayload::runler,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(2)), TabEkPayload::kule,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(2)), TabEkPayload::larva,
			TabEkPayload::new);

	/** Oyuncunun rünü (yoksa null). */
	public Run run(String ad) {
		for (Run r : runler) if (r.ad().equals(ad)) return r;
		return null;
	}

	public int kule(int takim) {
		return takim >= 0 && takim < kule.size() ? kule.get(takim) : 0;
	}

	public int larva(int takim) {
		return takim >= 0 && takim < larva.size() ? larva.get(takim) : 0;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
