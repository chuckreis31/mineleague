package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.mixin.EsyaDurumuAccessor;
import com.kuzencraft.sampiyonlar.client.mixin.EsyaKatmaniAccessor;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.util.ARGB;

/**
 * Eldeki eşyayı yarı saydam yapar (kameraya çok yakın dost, {@link YakinDost}): gövde saydamlaşırken silahı katı
 * kalmasın. Vanilya eşya modeli dokusuna göre "kesik" (saydamlıksız) çizim türüyle pişer ve rengi yalnız boyalı
 * yüzlerde okur; bu yüzden çizim durumundaki dörtgenler saydam eşya türüne kopyalanır ve her birine saydamlığı taşıyan
 * bir renk yuvası verilir. Yalnız o karenin çizim durumu değişir: eşya durumu her karede yeniden kurulur. Kopyalar eşya
 * modeli başına bir kez üretilir. Özel çizicili eşyalar (kalkan, üç dişli mızrak gibi) katı kalır.
 */
final class SaydamEsya {
	/** @param dortgenler saydam kopya @param yuva kopyanın istediği renk yuvası sayısı */
	private record Kopya(ItemQuads dortgenler, int yuva) {}

	/** Pişmiş model dörtgenleri → saydam kopyası (kimlikle: aynı model aynı nesneyi verir; kaynak paketi yenilenince eskir). */
	private static final Map<ItemQuads, Kopya> KOPYALAR = new IdentityHashMap<>();
	private static final int EN_COK_KOPYA = 256;

	private SaydamEsya() {}

	static void soldur(ItemStackRenderState durum, float alfa) {
		if (durum.isEmpty()) return;
		EsyaDurumuAccessor d = (EsyaDurumuAccessor) durum;
		ItemStackRenderState.LayerRenderState[] katmanlar = d.sampiyonlar$katmanlar();
		for (int i = 0; i < d.sampiyonlar$katmanSayisi(); i++) {
			ItemStackRenderState.LayerRenderState katman = katmanlar[i];
			ItemQuads asil = ((EsyaKatmaniAccessor) katman).sampiyonlar$dortgenler();
			if (asil.isEmpty()) continue;
			Kopya k = kopya(asil);
			IntList renkler = katman.tintLayers();
			int[] eski = renkler.toIntArray();
			renkler.clear();
			// Yuva 0: boyasız yüzler (beyaz); 1..: modelin kendi boyaları bir kayık
			renkler.add(ARGB.multiplyAlpha(-1, alfa));
			for (int y = 0; y < Math.max(eski.length, k.yuva() - 1); y++) renkler.add(ARGB.multiplyAlpha(y < eski.length ? eski[y] : -1, alfa));
			katman.setQuads(k.dortgenler());
		}
	}

	private static Kopya kopya(ItemQuads asil) {
		Kopya k = KOPYALAR.get(asil);
		if (k != null) return k;
		List<BakedQuad> liste = new ArrayList<>(asil.all().size());
		int yuva = 1;
		for (BakedQuad q : asil.all()) {
			BakedQuad.MaterialInfo m = q.materialInfo();
			int sira = m.isTinted() ? m.tintIndex() + 1 : 0;
			yuva = Math.max(yuva, sira + 1);
			boolean blok = m.sprite().atlasLocation().equals(TextureAtlas.LOCATION_BLOCKS);
			BakedQuad.MaterialInfo saydam = new BakedQuad.MaterialInfo(m.sprite(), ChunkSectionLayer.TRANSLUCENT,
					blok ? Sheets.translucentBlockItemSheet() : Sheets.translucentItemSheet(),
					blok ? Sheets.translucentBlockItemGlintSheet() : Sheets.translucentItemGlintSheet(),
					blok ? Sheets.translucentBlockItemGlintSpecialSheet() : Sheets.translucentItemGlintSpecialSheet(),
					sira, m.shadeDirectionOverride(), m.lightEmission());
			liste.add(new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), q.packedUV0(), q.packedUV1(), q.packedUV2(),
					q.packedUV3(), q.direction(), saydam));
		}
		k = new Kopya(ItemQuads.split(liste), yuva);
		if (KOPYALAR.size() >= EN_COK_KOPYA) KOPYALAR.clear();
		KOPYALAR.put(asil, k);
		return k;
	}
}
