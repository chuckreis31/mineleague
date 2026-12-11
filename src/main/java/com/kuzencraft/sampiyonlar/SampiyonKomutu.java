package com.kuzencraft.sampiyonlar;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /sampiyon  veya  /sampiyon sec – seçim ekranını açar
 * /sampiyon liste            – şampiyonları listeler
 * /sampiyon sec &lt;ad&gt;   – şampiyon seçer
 * /sampiyon birak            – şampiyonu bırakır
 * /sampiyon runler           – rün sayfaları koleksiyonunu açar
 * /sampiyon takim mavi|kirmizi|cik – takıma katıl / çık
 * /sampiyon ayar [yenile]    – (op) denge ayarlarını göster / dosyadan yeniden yükle
 * /sampiyon sifirla          – (op) bekleme sürelerini sıfırlar, test için
 * /sampiyon kukla dusman|dost [sayi] – (op) önüne antrenman kuklası koyar; /sampiyon kukla temizle hepsini kaldırır
 */
public final class SampiyonKomutu {
	private SampiyonKomutu() {}

	/** Önüne {@code sayi} kukla: 4 blok ileride, yan yana 2 blok arayla. */
	private static int kukla(ServerPlayer p, boolean dost, int sayi) {
		for (int i = 0; i < sayi; i++) {
			var k = com.kuzencraft.sampiyonlar.champion.Kukla.oyuncuyaKoy(p, dost, 4);
			if (k == null) return 0;
			if (sayi > 1) {
				net.minecraft.world.phys.Vec3 bakis = p.getLookAngle();
				net.minecraft.world.phys.Vec3 yan = new net.minecraft.world.phys.Vec3(-bakis.z, 0, bakis.x).normalize();
				k.snapTo(k.position().add(yan.scale((i - (sayi - 1) / 2.0) * 2)), k.getYRot(), 0);
			}
		}
		p.sendSystemMessage(Component.translatable(dost ? "sampiyonlar.komut.kukla_dost" : "sampiyonlar.komut.kukla_dusman", sayi));
		return sayi;
	}

	private static int takim(ServerPlayer oyuncu, String ad) {
		// Maç sürerken kimse takım değiştiremez: takımsız oyuncu da sonradan girip o takımın sisini/minimapini alamaz
		String hata = com.kuzencraft.sampiyonlar.mac.Mac.takimKontrol();
		if (hata != null) {
			oyuncu.sendSystemMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
			return 0;
		}
		Takimlar.katil(oyuncu, ad);
		oyuncu.sendSystemMessage(Component.translatable(ad == null ? "sampiyonlar.komut.takimdan_ciktin"
				: ad.equals(Takimlar.MAVI) ? "sampiyonlar.komut.mavi_katildin" : "sampiyonlar.komut.kirmizi_katildin"));
		return 1;
	}

	/** Antrenman aracı komutunu sunucu yetkisiyle çalıştır. */
	private static int antrenman(CommandSourceStack src, ServerPlayer p, int islem, int deger) {
		String hata = com.kuzencraft.sampiyonlar.mac.Antrenman.uygula(p, islem, deger);
		if (hata != null) {
			src.sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
			return 0;
		}
		src.sendSuccess(() -> Component.translatable("sampiyonlar.antrenman.tamam"), false);
		return 1;
	}

	/** Seçim ekranı; yerleştirilmiş Vadi'nin alanı dışında açılmaz (seçilemez: VadiDisiSampiyon). */
	private static int ekran(ServerPlayer oyuncu) {
		if (com.kuzencraft.sampiyonlar.mac.yerlesim.VadiDisiSampiyon.secimEngellendi(oyuncu)) return 0;
		ModNetworking.ekranAc(oyuncu);
		return 1;
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("sampiyon")
				.executes(ctx -> ekran(ctx.getSource().getPlayerOrException()))
				.then(Commands.literal("liste").executes(ctx -> {
					net.minecraft.network.chat.MutableComponent metin = Component.translatable("sampiyonlar.komut.liste");
					for (Champion c : ChampionRegistry.all()) {
						metin.append("\n - " + c.id() + " (").append(com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c)).append("): ").append(com.kuzencraft.sampiyonlar.Ceviri.yetenekAdlari(c));
					}
					ctx.getSource().sendSuccess(() -> metin, false);
					return 1;
				}))
				.then(Commands.literal("sec")
						.executes(ctx -> ekran(ctx.getSource().getPlayerOrException()))
						.then(Commands.argument("ad", StringArgumentType.word())
								.suggests((ctx, b) -> SharedSuggestionProvider.suggest(
										ChampionRegistry.all().stream().map(Champion::id), b))
								.executes(ctx -> {
									ServerPlayer oyuncu = ctx.getSource().getPlayerOrException();
									String ad = StringArgumentType.getString(ctx, "ad");
									Champion c = ChampionRegistry.get(ad);
									if (c == null) {
										ctx.getSource().sendFailure(Component.translatable("sampiyonlar.komut.sampiyon_yok", ad));
										return 0;
									}
									ModNetworking.sec(oyuncu, c.id());
									return 1;
								})))
				.then(Commands.literal("buyu")
						.executes(ctx -> {
							com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.bildir(ctx.getSource().getPlayerOrException());
							return 1;
						})
						.then(Commands.argument("tus", StringArgumentType.word())
								.suggests((ctx, b) -> SharedSuggestionProvider.suggest(java.util.List.of("f", "g"), b))
								.then(Commands.argument("buyu", StringArgumentType.word())
										.suggests((ctx, b) -> SharedSuggestionProvider.suggest(
												com.kuzencraft.sampiyonlar.stat.LolVeri.sihirdarBuyuleri().getAsJsonObject("buyuler").keySet().stream()
														.filter(com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri::secilebilir), b))
										.executes(ctx -> {
											ServerPlayer oyuncu = ctx.getSource().getPlayerOrException();
											String tus = StringArgumentType.getString(ctx, "tus").toLowerCase(java.util.Locale.ROOT);
											if (!tus.equals("f") && !tus.equals("g")) {
												ctx.getSource().sendFailure(Component.translatable("sampiyonlar.komut.tus_gh"));
												return 0;
											}
											String hata = com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.sec(oyuncu, tus.equals("f") ? 0 : 1,
													StringArgumentType.getString(ctx, "buyu"));
											if (hata != null) {
												ctx.getSource().sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
												return 0;
											}
											com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.bildir(oyuncu);
											return 1;
										}))))
				// Rün sayfaları koleksiyonu (maç dışında da; maçta görüntülenir, etkin sayfa değişmez)
				.then(Commands.literal("runler").executes(ctx -> {
					com.kuzencraft.sampiyonlar.stat.RunSayfalari.ekranAc(ctx.getSource().getPlayerOrException());
					return 1;
				}))
				// Son maçın maç sonu ekranını yeniden aç (kapatıldıysa)
				.then(Commands.literal("sonuc").executes(ctx -> {
					if (com.kuzencraft.sampiyonlar.mac.MacSonu.gonder(ctx.getSource().getPlayerOrException())) return 1;
					ctx.getSource().sendFailure(Component.translatable("sampiyonlar.mac_sonu.yok"));
					return 0;
				}))
				.then(Commands.literal("birak").executes(ctx -> {
					ModNetworking.sec(ctx.getSource().getPlayerOrException(), "");
					return 1;
				}))
				.then(Commands.literal("takim")
						.then(Commands.literal("mavi").executes(ctx -> takim(ctx.getSource().getPlayerOrException(), Takimlar.MAVI)))
						.then(Commands.literal("kirmizi").executes(ctx -> takim(ctx.getSource().getPlayerOrException(), Takimlar.KIRMIZI)))
						.then(Commands.literal("cik").executes(ctx -> takim(ctx.getSource().getPlayerOrException(), null))))
				.then(Commands.literal("ayar")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> {
							Ayarlar a = Ayarlar.get();
							ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.komut.ayar", String.format("%.2f", a.hasarCarpani),
									String.format("%.2f", a.pvpHasarCarpani), String.format("%.2f", a.beklemeCarpani), a.sampiyonlar.size()), false);
							return 1;
						})
						.then(Commands.literal("yenile").executes(ctx -> {
							String hata = Ayarlar.yukle();
							ctx.getSource().sendSuccess(() -> hata == null ? Component.translatable("sampiyonlar.komut.ayar_yuklendi")
									: Component.translatable("sampiyonlar.komut.ayar_okunamadi", hata), false);
							return hata == null ? 1 : 0;
						})))
				.then(Commands.literal("kukla")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("dusman").executes(ctx -> kukla(ctx.getSource().getPlayerOrException(), false, 1))
								.then(Commands.argument("sayi", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 10))
										.executes(ctx -> kukla(ctx.getSource().getPlayerOrException(), false,
												com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "sayi")))))
						.then(Commands.literal("dost").executes(ctx -> kukla(ctx.getSource().getPlayerOrException(), true, 1))
								.then(Commands.argument("sayi", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 10))
										.executes(ctx -> kukla(ctx.getSource().getPlayerOrException(), true,
												com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "sayi")))))
						.then(Commands.literal("temizle").executes(ctx -> {
							int n = com.kuzencraft.sampiyonlar.champion.Kukla.temizle(ctx.getSource().getServer());
							ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.komut.kukla_kaldirildi", n), false);
							return n;
						})))
				.then(Commands.literal("sifirla")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> {
							AbilityManager.sayaclariSifirla(ctx.getSource().getPlayerOrException());
							ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.komut.sifirlandi"), false);
							return 1;
						}))
				.then(Commands.literal("antrenman")
						.requires(src -> (src.getServer() != null && src.getServer().isSingleplayer())
								|| Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(src))
						.executes(ctx -> com.kuzencraft.sampiyonlar.mac.Antrenman.ekranAc(ctx.getSource().getPlayerOrException()) ? 1 : 0)
						.then(Commands.literal("sifirla").executes(ctx -> antrenman(ctx.getSource(),
								ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.BEKLEME_SIFIRLA, 0)))
						.then(Commands.literal("tazele").executes(ctx -> antrenman(ctx.getSource(),
								ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.CAN_MANA_DOLDUR, 0)))
						.then(Commands.literal("altin")
								.executes(ctx -> antrenman(ctx.getSource(), ctx.getSource().getPlayerOrException(),
										com.kuzencraft.sampiyonlar.network.AntrenmanPayload.ALTIN_VER, com.kuzencraft.sampiyonlar.mac.Antrenman.altinAdimi()))
								.then(Commands.argument("miktar", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, com.kuzencraft.sampiyonlar.mac.Antrenman.enFazlaAltin()))
										.executes(ctx -> antrenman(ctx.getSource(), ctx.getSource().getPlayerOrException(),
												com.kuzencraft.sampiyonlar.network.AntrenmanPayload.ALTIN_VER,
												com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "miktar")))))
						.then(Commands.literal("seviye")
								.then(Commands.argument("deger", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 20))
										.executes(ctx -> antrenman(ctx.getSource(), ctx.getSource().getPlayerOrException(),
												com.kuzencraft.sampiyonlar.network.AntrenmanPayload.SEVIYE_AYARLA,
												com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "deger")))))
						.then(Commands.literal("kukla")
								.then(Commands.literal("dusman").executes(ctx -> antrenman(ctx.getSource(),
										ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.KUKLA_DUSMAN, 0)))
								.then(Commands.literal("dost").executes(ctx -> antrenman(ctx.getSource(),
										ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.KUKLA_DOST, 0)))
								.then(Commands.literal("temizle").executes(ctx -> antrenman(ctx.getSource(),
										ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.KUKLA_TEMIZLE, 0))))
						.then(Commands.literal("minyon")
								.then(Commands.literal("ac").executes(ctx -> antrenman(ctx.getSource(),
										ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.MINYON_DEGISTIR, 1)))
								.then(Commands.literal("kapat").executes(ctx -> antrenman(ctx.getSource(),
										ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.MINYON_DEGISTIR, 2))))
						.then(Commands.literal("kule")
								.then(Commands.literal("ac").executes(ctx -> antrenman(ctx.getSource(),
										ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.KULE_DEGISTIR, 1)))
								.then(Commands.literal("kapat").executes(ctx -> antrenman(ctx.getSource(),
										ctx.getSource().getPlayerOrException(), com.kuzencraft.sampiyonlar.network.AntrenmanPayload.KULE_DEGISTIR, 2))))
						.then(Commands.literal("sure")
								.then(Commands.argument("saniye", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, com.kuzencraft.sampiyonlar.mac.Antrenman.enFazlaSureSn()))
										.executes(ctx -> antrenman(ctx.getSource(), ctx.getSource().getPlayerOrException(),
												com.kuzencraft.sampiyonlar.network.AntrenmanPayload.SURE_ILERI,
												com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "saniye")))))));
	}
}
