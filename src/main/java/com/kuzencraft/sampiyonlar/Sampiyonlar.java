package com.kuzencraft.sampiyonlar;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.minecraft.network.codec.ByteBufCodecs;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Sampiyonlar implements ModInitializer {
	public static final String MOD_ID = "sampiyonlar";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/**
	 * Oyuncunun seçtiği şampiyonun kimliği. Dünya kaydına yazılır, ölünce de korunur ve tüm oyunculara senkronlanır
	 * (başkalarının istemcisi şampiyon skinini çizebilsin diye).
	 */
	public static final AttachmentType<String> SECILI_SAMPIYON = AttachmentRegistry.<String>builder()
			.persistent(Codec.STRING)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all())
			.buildAndRegister(id("secili_sampiyon"));

	/** Seçili iki sihirdar büyüsü ("sicrama,tutusturma"); kalıcı, istemciye eşitlenir. */
	public static final AttachmentType<String> SIHIRDAR_BUYULERI = AttachmentRegistry.<String>builder()
			.persistent(Codec.STRING)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(id("sihirdar_buyuleri"));

	/** Rün sayfası ("ana,k1,k2,k3,i1,i2,p1,p2,p3"; yoksa şampiyona/role göre öneri; stat/Runler); kalıcı, istemciye eşitlenir. */
	public static final AttachmentType<String> RUN_SAYFASI = AttachmentRegistry.<String>builder()
			.persistent(Codec.STRING)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(id("run_sayfasi"));

	/** Kayıtlı rün sayfaları + etkin sayfa (stat/RunSayfalari); kalıcı, ölünce kalır, yalnız kendisine eşitlenir. */
	public static final AttachmentType<com.kuzencraft.sampiyonlar.stat.RunSayfalari.Koleksiyon> RUN_SAYFALARI =
			AttachmentRegistry.<com.kuzencraft.sampiyonlar.stat.RunSayfalari.Koleksiyon>builder()
					.persistent(com.kuzencraft.sampiyonlar.stat.RunSayfalari.Koleksiyon.CODEC)
					.copyOnDeath()
					.syncWith(com.kuzencraft.sampiyonlar.stat.RunSayfalari.Koleksiyon.AG, AttachmentSyncPredicate.targetOnly())
					.buildAndRegister(id("run_sayfalari"));

	/** Seçili rol (ust, orman, orta, alt, destek; "" = yok); kalıcı, istemciye eşitlenir. */
	public static final AttachmentType<String> ROL = AttachmentRegistry.<String>builder()
			.persistent(Codec.STRING)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(id("rol"));

	/** Takım nexusu (maçta her üste bir tane). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.Nexus> NEXUS = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("nexus"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.Nexus>of(com.kuzencraft.sampiyonlar.mac.Nexus::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(2.6F, 3.6F).fireImmune().noSave().noSummon().clientTrackingRange(16)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("nexus"))));

	/** Koridor minyonu (maçta dalgalar hâlinde). */
	/** Antrenman kuklası (/sampiyon kukla). Kaydedilmez: dünyayı kapatınca kalkar. */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.champion.Kukla> KUKLA = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("kukla"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.champion.Kukla>of(com.kuzencraft.sampiyonlar.champion.Kukla::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(0.6F, 1.95F).noSave().noSummon().clientTrackingRange(10)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("kukla"))));

	/** Çağrılmış yoldaş (Kor Kız'ın Ateş Ayısı; champion/Yoldas). Kaydedilmez. */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.champion.Yoldas> YOLDAS = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("yoldas"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.champion.Yoldas>of(com.kuzencraft.sampiyonlar.champion.Yoldas::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(1.3F, 1.4F).fireImmune().noSave().noSummon().clientTrackingRange(10)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("yoldas"))));

	/** Totem (ward): gizli totem ve kontrol totemi (mac/Totemler). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.Totem> TOTEM = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("totem"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.Totem>of(com.kuzencraft.sampiyonlar.mac.Totem::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(0.5F, 0.9F).fireImmune().noSave().noSummon().clientTrackingRange(10)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("totem"))));

	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.Minyon> MINYON = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("minyon"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.Minyon>of(com.kuzencraft.sampiyonlar.mac.Minyon::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(0.6F, 1.95F).noSave().noSummon().clientTrackingRange(10)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("minyon"))));

	/** Koridor/nexus kulesi ve inhibitör (boyutları türe göre; haritadaki taş yapının içinde, görünmez). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.Kule> KULE = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("kule"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.Kule>of(com.kuzencraft.sampiyonlar.mac.Kule::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(5F, 8F).fireImmune().noSave().noSummon().clientTrackingRange(16)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("kule"))));
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.Inhibitor> INHIBITOR = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("inhibitor"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.Inhibitor>of(com.kuzencraft.sampiyonlar.mac.Inhibitor::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(5F, 4F).fireImmune().noSave().noSummon().clientTrackingRange(16)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("inhibitor"))));

	/** Orman canavarları: tek sınıf, görünüşe göre ayrı türler (her biri kendi vanilla modeliyle çizilir). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.OrmanCanavari> ORMAN_GOLEM = ormanTuru("orman_golem", 1.4F, 2.7F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.OrmanCanavari> ORMAN_RAVAGER = ormanTuru("orman_ravager", 1.95F, 2.2F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.OrmanCanavari> ORMAN_KURBAGA = ormanTuru("orman_kurbaga", 0.5F, 0.5F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.OrmanCanavari> ORMAN_KURT = ormanTuru("orman_kurt", 0.6F, 0.85F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.OrmanCanavari> ORMAN_TAVUK = ormanTuru("orman_tavuk", 0.4F, 0.7F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.OrmanCanavari> ORMAN_KAYA = ormanTuru("orman_kaya", 1.4F, 1.4F);

	/** Nehir yengeci (kaplumbağa modeli; orman canavarının alt sınıfı). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.NehirYengeci> NEHIR_YENGECI = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("nehir_yengeci"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.NehirYengeci>of(com.kuzencraft.sampiyonlar.mac.NehirYengeci::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(1.2F, 0.4F).noSave().noSummon().clientTrackingRange(10)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("nehir_yengeci"))));

	/** Ejderha (phantom modeli) ve Baron (wither modeli). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.EpikCanavar> EPIK_EJDER = epikTuru("epik_ejder", 0.9F, 0.5F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.EpikCanavar> EPIK_BARON = epikTuru("epik_baron", 0.9F, 3.5F);
	/** Mor Larva (gümüşçün modeli), çukur kıymığı (endermit), Çukur Gözcüsü (koklayıcı). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.EpikCanavar> EPIK_LARVA = epikTuru("epik_larva", 0.4F, 0.3F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.EpikCanavar> EPIK_KIYMIK = epikTuru("epik_kiymik", 0.4F, 0.3F);
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.EpikCanavar> EPIK_GOZCU = epikTuru("epik_gozcu", 1.9F, 1.75F);
	/** Larva Açlığı kıymığı ve paralı Gözcü: koridorda yürüyen dost birimler (minyon alt sınıfları). */
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.SaldiriKiymigi> LARVA_KIYMIGI = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("larva_kiymigi"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.SaldiriKiymigi>of(com.kuzencraft.sampiyonlar.mac.SaldiriKiymigi::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(0.4F, 0.3F).noSave().noSummon().clientTrackingRange(10)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("larva_kiymigi"))));
	public static final net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.GozcuParali> PARALI_GOZCU = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id("parali_gozcu"),
			net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.GozcuParali>of(com.kuzencraft.sampiyonlar.mac.GozcuParali::new,
							net.minecraft.world.entity.MobCategory.MISC)
					.sized(1.9F, 1.75F).noSave().noSummon().clientTrackingRange(12)
					.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id("parali_gozcu"))));

	private static net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.EpikCanavar> epikTuru(String ad, float w, float h) {
		return net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id(ad),
				net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.EpikCanavar>of(com.kuzencraft.sampiyonlar.mac.EpikCanavar::new,
								net.minecraft.world.entity.MobCategory.MISC)
						.sized(w, h).fireImmune().noSave().noSummon().clientTrackingRange(12)
						.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id(ad))));
	}

	private static net.minecraft.world.entity.EntityType<com.kuzencraft.sampiyonlar.mac.OrmanCanavari> ormanTuru(String ad, float w, float h) {
		return net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE, id(ad),
				net.minecraft.world.entity.EntityType.Builder.<com.kuzencraft.sampiyonlar.mac.OrmanCanavari>of(com.kuzencraft.sampiyonlar.mac.OrmanCanavari::new,
								net.minecraft.world.entity.MobCategory.MISC)
						.sized(w, h).noSave().noSummon().clientTrackingRange(10)
						.build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, id(ad))));
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		Ayarlar.yukle();
		// Minecraft en yüksek canı 1024'te keser; LoL şampiyonları (eşyalarla) 5000+ olabilir
		((com.kuzencraft.sampiyonlar.mixin.RangedAttributeErisim) net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH.value())
				.sampiyonlar$setMaxValue(100000);
		com.kuzencraft.sampiyonlar.stat.LolVeri.yukle();
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(NEXUS,
				com.kuzencraft.sampiyonlar.mac.Nexus.ozellikler());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(KULE,
				com.kuzencraft.sampiyonlar.mac.VadiYapisi.ozellikler());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(INHIBITOR,
				com.kuzencraft.sampiyonlar.mac.VadiYapisi.ozellikler());
		for (var t : java.util.List.of(EPIK_EJDER, EPIK_BARON, EPIK_LARVA, EPIK_KIYMIK, EPIK_GOZCU)) {
			net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(t,
					com.kuzencraft.sampiyonlar.mac.EpikCanavar.ozellikler());
		}
		for (var t : java.util.List.of(ORMAN_GOLEM, ORMAN_RAVAGER, ORMAN_KURBAGA, ORMAN_KURT, ORMAN_TAVUK, ORMAN_KAYA, NEHIR_YENGECI)) {
			net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(t,
					com.kuzencraft.sampiyonlar.mac.OrmanCanavari.ozellikler());
		}
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(MINYON,
				com.kuzencraft.sampiyonlar.mac.Minyon.ozellikler());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(LARVA_KIYMIGI,
				com.kuzencraft.sampiyonlar.mac.Minyon.ozellikler());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(PARALI_GOZCU,
				com.kuzencraft.sampiyonlar.mac.Minyon.ozellikler());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TOTEM,
				com.kuzencraft.sampiyonlar.mac.Totem.ozellikler());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(KUKLA,
				com.kuzencraft.sampiyonlar.champion.Kukla.ozellikler());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(YOLDAS,
				com.kuzencraft.sampiyonlar.champion.Yoldas.ozellikler());
		com.kuzencraft.sampiyonlar.champion.YerlesikBirim.kaydet(); // taret / bitki (Parti 19)
		com.kuzencraft.sampiyonlar.champion.Kalinti.kaydet(); // kalıntı / hortlak (Parti 24)
		com.kuzencraft.sampiyonlar.champion.Kukla.init();
		com.kuzencraft.sampiyonlar.mac.ModSesleri.init(); // arayüz sesleri (Ar-Ge 25 P2)
		ChampionRegistry.init();
		java.util.Objects.requireNonNull(com.kuzencraft.sampiyonlar.champion.ModelBayraklari.BAYRAKLAR); // eşitlenen ek iki tarafta da kayıtlı olsun
		ModNetworking.init();
		com.kuzencraft.sampiyonlar.stat.RunSayfalari.init(); // kayıtlı rün sayfaları (paketler, eski tek sayfadan geçiş)
		com.kuzencraft.sampiyonlar.champion.TozTamponu.init(); // takım renkli toz: tick sonunda oyuncu başına tek paket
		AbilityManager.init();
		com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.init();
		com.kuzencraft.sampiyonlar.mac.Mac.init();
		com.kuzencraft.sampiyonlar.mac.Botlar.init();
		com.kuzencraft.sampiyonlar.mac.Lobi.init(); // takım seçme lobisi (/vadi baslat)
		com.kuzencraft.sampiyonlar.mac.yerlesim.VadiGirisi.init(); // normal dünyadaki Vadi alanı: giriş isteği, maçta yabancıyı itme
		com.kuzencraft.sampiyonlar.mac.yerlesim.VadiDisiSampiyon.init(); // yerleştirilmiş Vadi: şampiyon alanın dışında / maç sonunda bırakılır
		com.kuzencraft.sampiyonlar.mac.UzakGonderici.init();
		com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.init();
		com.kuzencraft.sampiyonlar.champion.Olumsuzluk.init(); // ölümsüzlerin altın can çubuğu herkese
		com.kuzencraft.sampiyonlar.champion.CubukBilgisi.init(); // can çubuğunda seviye + kaynak (sis süzgeçli)
		com.kuzencraft.sampiyonlar.stat.BirimGorunumu.init(); // Ar-Ge 23: birimlerin görünen durumu (sis süzgeçli)
		com.kuzencraft.sampiyonlar.stat.SonVurus.init(); // son vuruş göstergesi (sis süzgeçli)
		com.kuzencraft.sampiyonlar.stat.SavasSayilari.init(); // Ar-Ge 23 A4: uçan savaş sayıları
		com.kuzencraft.sampiyonlar.stat.HasarYonu.init(); // Ar-Ge 27 C: hasar parlaması + yön (yalnız alan oyuncuya)
		com.kuzencraft.sampiyonlar.stat.IstatistikBilgisi.init(); // istatistik kutusu: kendi + incelenen birim (sis süzgeçli)
		com.kuzencraft.sampiyonlar.stat.EtkiListesi.init(); // etki çubuğu: güçlendirme/zayıflatma (Ar-Ge 23 A1)
		com.kuzencraft.sampiyonlar.mac.TabEkBilgisi.init(); // Tab: rünler, kule ve larva sayısı (Ar-Ge 23 A10)
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, selection) -> {
			SampiyonKomutu.register(dispatcher);
			com.kuzencraft.sampiyonlar.mac.VadiKomutu.register(dispatcher);
			com.kuzencraft.sampiyonlar.mac.Teslim.komutKaydet(dispatcher);
			com.kuzencraft.sampiyonlar.mac.Geribildirim.komutKaydet(dispatcher);
			KomutDili.takmaAdlarEkle(dispatcher); // en sonda: yukarıdaki Türkçe ağaçlara dil takma adları + /mineleague
		});
		LOGGER.info("Şampiyon Yetenekleri yüklendi: {} şampiyon", ChampionRegistry.all().size());
	}
}
