package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Vadi kalkanı §2: stat arındırma (genel, mod adına bakmaz). Kalkana girişte oyuncunun <b>bütün</b> öznitelik örnekleri
 * taranır:
 * <ul>
 *   <li>{@code sampiyonlar} (ve {@code sunucu.izinliAdAlanlari}) değiştiricileri kalır: LoL statları
 *       ({@code stat/StatMotoru}: {@code sampiyonlar:lol_can}, {@code lol_hiz}), kitle kontrol, eşya bonusları.</li>
 *   <li>{@code minecraft} ad alanındaki <b>geçici</b> değiştiriciler kalır (koşma, zırh/el eşyası, iksir): kaynağı kendisi
 *       kaldırır/yeniler (envanter kasaya gidince zırhınki bir sonraki tick'te düşer).</li>
 *   <li>Duran etkilerin değiştiricileri ({@code minecraft:effect.speed}...; vanilya bunları kalıcı listeye yazar) etkiyle
 *       birlikte yaşar: dokunulmaz, saklanmaz. Kaldırılan etkininki etkiyle zaten gitti ({@link EtkiKalkani} önce çalışır).</li>
 *   <li>Diğer bütün değiştiriciler kaldırılır. <b>Kalıcı</b> olanlar (oyuncu verisine yazılan) saklanır ve maç sonunda geri
 *       yazılır; <b>geçici</b> olanlar saklanmaz: kaynakları (ek yuva eşyası, mod etkisi, modun tick'i) kalkan bitince
 *       kendisi yeniden ekler. Geri yazmak çift kayda yol açabilirdi (ekleme kapısı aynı kimliği ikinci kez görünce
 *       {@code IllegalArgumentException} atar).</li>
 *   <li>Taban değeri varsayılandan farklı her öznitelik (mod öznitelikleri dahil: {@code spell_power:*}...) varsayılana çekilir,
 *       eskisi saklanır. Varsayılan = varlık türünün kaynağı ({@code Player.createAttributes}), yoksa özniteliğin kendisi.</li>
 * </ul>
 * Kalkan süresince yabancı ad alanlı değiştirici eklenemez ({@link #engelle}, {@code mixin/KalkanOznitelikMixin}); minecraft
 * ad alanı serbest (vanilya kuralları: koşma, ekipman).
 * <p><b>Statlar'la sıra:</b> modun bütün oyuncu değiştiricileri {@code sampiyonlar} ad alanında ve geçici, tabana dokunmaz;
 * {@code StatMotoru.uygula} can değiştiricisini tabana göre hesaplar (hedef − taban) ve her tick eşitler. Arındırma tabanı
 * değiştirdiğinde bir sonraki tick LoL canı yine doğru çıkar; maç sonunda taban geri gelince de öyle. Çakışma yok.
 */
public final class StatArindirma {
	private StatArindirma() {}

	/** Saklanan öznitelik hâli: değiştiyse eski taban, kaldırılan kalıcı değiştiriciler. */
	public record Oznitelik(Identifier id, boolean tabanDegisti, double taban, List<AttributeModifier> degistiriciler) {
		public static final Codec<Oznitelik> CODEC = RecordCodecBuilder.create(i -> i.group(
				Identifier.CODEC.fieldOf("id").forGetter(Oznitelik::id),
				Codec.BOOL.optionalFieldOf("tabanDegisti", false).forGetter(Oznitelik::tabanDegisti),
				Codec.DOUBLE.optionalFieldOf("taban", 0.0).forGetter(Oznitelik::taban),
				AttributeModifier.CODEC.listOf().optionalFieldOf("degistiriciler", List.of()).forGetter(Oznitelik::degistiriciler))
				.apply(i, Oznitelik::new));
	}

	/** {@code minecraft} ad alanı mı (vanilya kuralları)? */
	static boolean vanilya(Identifier id) {
		return Identifier.DEFAULT_NAMESPACE.equals(id.getNamespace());
	}

	/** Bir özniteliğe yapılacak arındırma: kaldırılacak değiştiriciler (kalıcı mı), yeni taban (NaN = dokunma). */
	private record Is(Identifier id, AttributeInstance ornek, List<AttributeModifier> kaldir, Set<Identifier> kalicilar, double yeniTaban) {}

	/**
	 * Arındırır; önceki kayıt (yeniden bağlanma, aynı oyuncu ikinci kez) varsa ona ekler: ilk saklanan taban asıl taban kalır.
	 * Atomik (Ar-Ge 15 F1): önce bütün öznitelikler yalnız okunur ve saklanacak hâl kasaya <b>yazılır</b>, sonra değiştirilir
	 * (öznitelik başına hata kalkanı). Yarıda kalan arındırmada saklanan hâl kaybolmaz; {@link #geriYaz} tekrar edilebilir
	 * (değiştirici varsa eklemez, tabanı yazar), fazladan saklanan zarar vermez.
	 */
	static void arindir(ServerPlayer p, Kalkan.Kayit kasa, Kalkan.Rapor rapor) {
		Map<Identifier, Oznitelik> kayit = new LinkedHashMap<>();
		for (Oznitelik o : kasa.oznitelikler) kayit.put(o.id(), o);
		List<Is> isler = new ArrayList<>();
		KalkanHaritasi harita = KalkanHaritasi.of(p.getAttributes());
		// Duran etkilerin değiştiricileri: etkinin kendisine ait (etki bitince vanilya kaldırır); saklanırsa maç sonunda sahipsiz kalırdı
		Set<Identifier> etkininki = new HashSet<>();
		for (net.minecraft.world.effect.MobEffectInstance e : p.getActiveEffects()) {
			e.getEffect().value().createModifiers(e.getAmplifier(), (oz, m) -> etkininki.add(m.id()));
		}
		for (Map.Entry<Holder<Attribute>, AttributeInstance> en : List.copyOf(harita.sampiyonlar$ornekler().entrySet())) {
			Holder<Attribute> h = en.getKey();
			AttributeInstance ornek = en.getValue();
			Identifier id = h.unwrapKey().map(ResourceKey::identifier).orElse(null);
			if (id == null) continue;
			Oznitelik eski = kayit.get(id);
			boolean tabanDegisti = eski != null && eski.tabanDegisti();
			double taban = eski != null ? eski.taban() : 0;
			List<AttributeModifier> saklanan = new ArrayList<>(eski != null ? eski.degistiriciler() : List.of());
			Set<Identifier> kalicilar = new HashSet<>();
			for (AttributeModifier m : ornek.getPermanentModifiers()) kalicilar.add(m.id());
			List<AttributeModifier> kaldir = new ArrayList<>();
			for (AttributeModifier m : ornek.getModifiers()) {
				boolean kalici = kalicilar.contains(m.id());
				if (KalkanAyarlari.modSerbest(m.id().getNamespace()) || (!kalici && vanilya(m.id())) || etkininki.contains(m.id())) continue;
				kaldir.add(m);
				if (kalici && saklanan.stream().noneMatch(s -> s.id().equals(m.id()))) saklanan.add(m);
			}
			double varsayilan = harita.sampiyonlar$varsayilanTaban(h);
			boolean tabanCek = Math.abs(ornek.getBaseValue() - varsayilan) > 1.0E-9;
			if (tabanCek && !tabanDegisti) {
				tabanDegisti = true;
				taban = ornek.getBaseValue();
			}
			if (!kaldir.isEmpty() || tabanCek) isler.add(new Is(id, ornek, kaldir, kalicilar, tabanCek ? varsayilan : Double.NaN));
			if (!kaldir.isEmpty() || tabanCek || eski != null) kayit.put(id, new Oznitelik(id, tabanDegisti, taban, List.copyOf(saklanan)));
		}
		kayit.values().removeIf(o -> !o.tabanDegisti() && o.degistiriciler().isEmpty());
		// Önce kayıt (oyuncu verisi), sonra değişiklik
		kasa.oznitelikler = List.copyOf(kayit.values());
		kasa.yaz();
		for (Is is : isler) {
			KalkanHatasi.calistir(p, "stat arındırma: " + is.id(), () -> {
				for (AttributeModifier m : is.kaldir()) {
					is.ornek().removeModifier(m.id());
					rapor.adAlani(m.id().getNamespace());
					if (is.kalicilar().contains(m.id())) rapor.kaliciDegistirici++;
					else rapor.geciciDegistirici++;
				}
				if (!Double.isNaN(is.yeniTaban())) {
					is.ornek().setBaseValue(is.yeniTaban());
					rapor.taban++;
					rapor.adAlani(is.id().getNamespace());
				}
			});
		}
	}

	/** Saklanan hâli geri yazar (bayrak önce kalkmış olmalı: kendi geri yazmamız da engellenmesin). Öznitelik başına hata kalkanı. */
	static void geriYaz(ServerPlayer p, List<Oznitelik> kayit) {
		for (Oznitelik o : kayit) {
			KalkanHatasi.calistir(p, "çıkış: stat " + o.id(), () -> {
				Optional<Holder.Reference<Attribute>> h = BuiltInRegistries.ATTRIBUTE.get(o.id());
				AttributeInstance ornek = h.isPresent() ? p.getAttribute(h.get()) : null;
				if (ornek == null) {
					Sampiyonlar.LOGGER.warn("Vadi kalkanı: {} özniteliği artık yok ya da oyuncuda değil, geri yazılamadı ({})", o.id(), p.getScoreboardName());
					return;
				}
				if (o.tabanDegisti()) ornek.setBaseValue(o.taban());
				for (AttributeModifier m : o.degistiriciler()) {
					if (!ornek.hasModifier(m.id())) ornek.addPermanentModifier(m);
				}
			});
		}
	}

	/** Haritanın kalkan bayrağı (girişte, yeniden bağlanmada; çıkışta kalkar). */
	static void bayrak(ServerPlayer p, boolean kalkanda) {
		KalkanHaritasi.of(p.getAttributes()).sampiyonlar$kalkanAyarla(kalkanda);
	}

	/** Mixin kapısı: bu değiştirici kalkan altındaki haritaya eklenemez mi? (Sayılır, ad alanı ilk seferde konsola.) */
	public static boolean engelle(AttributeMap harita, AttributeModifier m) {
		if (!KalkanHaritasi.of(harita).sampiyonlar$kalkanda() || !KalkanAyarlari.statArindirma()) return false;
		String ad = m.id().getNamespace();
		if (KalkanAyarlari.modSerbest(ad) || vanilya(m.id())) return false;
		Kalkan.engellendi(Kalkan.ENGELLENEN_DEGISTIRICI, ad, m.id().toString());
		return true;
	}
}
