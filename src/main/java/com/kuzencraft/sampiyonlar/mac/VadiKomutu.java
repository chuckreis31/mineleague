package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiKapilari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sihirdar Vadisi maç komutları.
 * <pre>
 * /vadi                       durum ve yardım
 * /vadi katil [mavi|kirmizi]  takıma katıl (boşsa az kişili takım)
 * /vadi ayril                 takımdan çık
 * /vadi skor                  K/Ö/A tablosu
 * /vadi baslat                (op) takım seçme lobisini aç (Lobi; ekrandan "Başlat" → şampiyon seçimi)
 * /vadi baslat hemen          (op) lobisiz, şu anki takımlarla şampiyon seçimini başlat
 * /vadi lobi                  lobi açıksa takım seçme ekranını yeniden aç
 * /vadi bitir [mavi|kirmizi]  (op) maçı iptal et ya da kazanan ilan et
 * /vadi nokta mavi|kirmizi    (op) üssü bulunduğun yere koy
 * /vadi nokta harita          (op) Sihirdar Vadisi haritasının hazır üsleri
 * /vadi kur [onay]            (op) hazır Sihirdar Vadisi haritasını ayrı vadi boyutuna kurar (VadiHaritasi, VadiBoyutu)
 * /vadi kur ozgun [onay [y]]  (op) modun kendi ürettiği özgün haritayı kurar (VadiUretici)
 * /vadi onar                  (op) hazır haritayı paketteki hâline döndürür (HaritaOnarim; maç başında kendiliğinden)
 * /vadi yerlestir [konum [onay]|iptal]  (op) Vadi'yi bu dünyaya yerleştir: argümansız kalıp önizlemesi, konum = merkez (Yerlesim)
 * /vadi yerlesim durum|kaldir [onay]    (op) yerleşimin durumu / kaldırma (yedek geri yazılır)
 * /vadi kapi ekle <köşe> <köşe>|liste|temizle  (op) giriş kapısı: kutudaki bariyerler maç yokken açık, maçta dolu (VadiKapilari)
 * /vadi mod [klasik|aram]     (op) bir sonraki maçın modu (varsayılan: seçili haritanınki; MacModu)
 * /vadi git                   (op) maç dışında haritaya git (bulunduğun yer kaydedilir)
 * /vadi don                   vadiye girmeden önceki yerine dön
 * /vadi izle                  maç sürerken izleyici olarak Vadi'ye git (kadroda olmayan herkes)
 * </pre>
 */
public final class VadiKomutu {
	private VadiKomutu() {}

	public static void register(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("vadi")
				.executes(VadiKomutu::durum)
				.then(Commands.literal("katil")
						.executes(ctx -> katil(ctx, null))
						.then(Commands.literal("mavi").executes(ctx -> katil(ctx, Takimlar.MAVI)))
						.then(Commands.literal("kirmizi").executes(ctx -> katil(ctx, Takimlar.KIRMIZI))))
				.then(Commands.literal("ayril").executes(VadiKomutu::ayril))
				.then(Botlar.komut())
				.then(Commands.literal("git").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(VadiKomutu::git))
				.then(Commands.literal("don").executes(VadiKomutu::don))
				.then(Commands.literal("izle").executes(ctx -> { // maçı izleyici olarak izle (Izleyiciler)
					String hata = Izleyiciler.izlet(ctx.getSource().getPlayerOrException());
					if (hata != null) {
						ctx.getSource().sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
						return 0;
					}
					ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.izleyici.izliyorsun"), false);
					return 1;
				}))
				// Vadi kalkanı: maç sonunda envantere sığmayan (taşan) eşyaları al
				.then(Commands.literal("kasa").executes(ctx -> sonuc(ctx, com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan.tasanAl(ctx.getSource().getPlayerOrException()))))
				.then(Commands.literal("skor").executes(ctx -> {
					MinecraftServer server = ctx.getSource().getServer();
					Mac.skorTablosu(server).forEach(c -> ctx.getSource().sendSuccess(() -> c, false));
					return 1;
				}))
				// /vadi baslat: takım seçme lobisi (Lobi); /vadi baslat hemen: lobisiz, şu anki takımlarla seçime geç
				.then(Commands.literal("baslat").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> sonuc(ctx, Lobi.ac(ctx.getSource().getServer())))
						.then(Commands.literal("hemen").executes(ctx -> sonuc(ctx, Mac.baslat(ctx.getSource().getServer())))))
				.then(Commands.literal("lobi").executes(ctx -> sonuc(ctx, Lobi.goster(ctx.getSource().getPlayerOrException()))))
				.then(Commands.literal("bitir").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> {
							Mac.iptal(ctx.getSource().getServer());
							return 1;
						})
						.then(Commands.literal("mavi").executes(ctx -> {
							Mac.bitir(ctx.getSource().getServer(), Takimlar.MAVI);
							return 1;
						}))
						.then(Commands.literal("kirmizi").executes(ctx -> {
							Mac.bitir(ctx.getSource().getServer(), Takimlar.KIRMIZI);
							return 1;
						})))
				// Seçili harita (Ar-Ge 26 §2: maç, kurulum, git, onarım bu haritayla)
				.then(Commands.literal("harita").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> HaritaSecimi.goster(ctx.getSource()))
						.then(Commands.argument("kimlik", com.mojang.brigadier.arguments.StringArgumentType.word())
								.suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(HaritaTanimi.kimlikler(), b))
								.executes(ctx -> HaritaSecimi.komut(ctx.getSource(),
										com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "kimlik")))))
				// Maç modu (Ar-Ge 26 aşama 4): bir sonraki maç klasik mi ARAM mı (varsayılan: seçili haritanınki)
				.then(Commands.literal("mod").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> MacModu.goster(ctx.getSource()))
						.then(Commands.literal("klasik").executes(ctx -> MacModu.komut(ctx.getSource(), MacModu.KLASIK)))
						.then(Commands.literal("aram").executes(ctx -> MacModu.komut(ctx.getSource(), MacModu.ARAM))))
				.then(Commands.literal("kur").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> VadiHaritasi.bilgi(ctx.getSource()))
						.then(Commands.literal("onay").executes(ctx -> VadiHaritasi.komut(ctx.getSource())))
						// Modun kendi ürettiği (özgün) harita: eski /vadi kur
						.then(Commands.literal("ozgun")
								.executes(ctx -> VadiUretici.bilgi(ctx.getSource()))
								.then(Commands.literal("onay").executes(ctx -> VadiUretici.komut(ctx.getSource(), null))
										.then(Commands.argument("y", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-64, 300))
												.executes(ctx -> VadiUretici.komut(ctx.getSource(),
														com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "y")))))))
				.then(Commands.literal("onar").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> HaritaOnarim.komut(ctx.getSource())))
				// Vadi'yi gerçek dünyaya yerleştirme (Ar-Ge 13; mac.yerlesim.Yerlesim)
				.then(Commands.literal("yerlestir").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> Yerlesim.kalipAc(ctx.getSource()))
						.then(Commands.literal("iptal").executes(ctx -> Yerlesim.iptal(ctx.getSource())))
						.then(Commands.argument("konum", BlockPosArgument.blockPos())
								.executes(ctx -> Yerlesim.sor(ctx.getSource(), BlockPosArgument.getBlockPos(ctx, "konum")))
								.then(Commands.literal("onay").executes(ctx -> Yerlesim.yerlestir(ctx.getSource(), BlockPosArgument.getBlockPos(ctx, "konum"))))))
				.then(Commands.literal("yerlesim").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("durum").executes(ctx -> Yerlesim.durum(ctx.getSource())))
						.then(Commands.literal("kaldir").executes(ctx -> Yerlesim.kaldirSor(ctx.getSource()))
								.then(Commands.literal("onay").executes(ctx -> Yerlesim.kaldir(ctx.getSource())))))
				// Giriş kapısı (yerlesim.VadiKapilari): maç yokken açık, maçta bariyer
				.then(Commands.literal("kapi").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("ekle").then(Commands.argument("kose1", BlockPosArgument.blockPos())
								.then(Commands.argument("kose2", BlockPosArgument.blockPos()).executes(VadiKomutu::kapiEkle))))
						.then(Commands.literal("liste").executes(VadiKomutu::kapiListe))
						.then(Commands.literal("temizle").executes(ctx -> {
							int n = VadiKapilari.temizle(ctx.getSource().getServer());
							ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.vadi.kapi_temizlendi", n), true);
							return n;
						})))
				.then(Commands.literal("kamp").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(VadiKomutu::kampTasi)
						.then(Commands.literal("liste").executes(VadiKomutu::kampListe)))
				.then(Commands.literal("nokta").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("mavi").executes(ctx -> nokta(ctx, Takimlar.MAVI)))
						.then(Commands.literal("kirmizi").executes(ctx -> nokta(ctx, Takimlar.KIRMIZI)))
						.then(Commands.literal("harita").executes(ctx -> {
							if (!HaritaTanimi.tanimli()) {
								ctx.getSource().sendFailure(Component.translatable("sampiyonlar.vadi.hazir_yok"));
								return 0;
							}
							VadiNoktalari eski = VadiNoktalari.get(ctx.getSource().getServer()), yeni = VadiNoktalari.vadiHaritasi();
							if (eski.yerlestirildi) yeni.yerlesimAyarla(eski.yerlesim()); // yerleşim kalır, ölçümler yerel
							VadiNoktalari.kaydet(ctx.getSource().getServer(), yeni);
							ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.vadi.harita_usleri"), true);
							return 1;
						}))));
	}

	/** /vadi kapi ekle: kutudaki bariyerler giriş kapısı olur. */
	private static int kapiEkle(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		var a = BlockPosArgument.getLoadedBlockPos(ctx, "kose1");
		var b = BlockPosArgument.getLoadedBlockPos(ctx, "kose2");
		int[] sayi = new int[1];
		String hata = VadiKapilari.ekle(ctx.getSource().getLevel(), a, b, sayi);
		if (hata != null) {
			ctx.getSource().sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
			return 0;
		}
		VadiKapilari.esitle(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> Component.translatable(VadiKapilari.kapaliOlmali() ? "sampiyonlar.vadi.kapi_eklendi_kapali"
				: "sampiyonlar.vadi.kapi_eklendi", sayi[0]), true);
		return sayi[0];
	}

	/** /vadi kapi liste */
	private static int kapiListe(CommandContext<CommandSourceStack> ctx) {
		var l = VadiKapilari.kapilar(ctx.getSource().getServer());
		if (l.isEmpty()) {
			ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.vadi.kapi_yok"), false);
			return 0;
		}
		net.minecraft.network.chat.MutableComponent m = Component.translatable(VadiKapilari.kapaliOlmali() ? "sampiyonlar.vadi.kapilar_kapali"
				: "sampiyonlar.vadi.kapilar_acik");
		for (VadiKapilari.Kapi k : l) {
			var p = k.hucreler().get(0);
			m.append("\n").append(Component.translatable("sampiyonlar.vadi.kapi_satir", k.boyut().identifier().toString(), p.getX(), p.getY(),
					p.getZ(), k.hucreler().size()));
		}
		ctx.getSource().sendSuccess(() -> m, false);
		return l.size();
	}

	/** /vadi kamp: en yakın orman kampını oyuncunun durduğu yere taşır ve dünyaya kaydeder. */
	private static int kampTasi(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer p = ctx.getSource().getPlayerOrException();
		MinecraftServer server = ctx.getSource().getServer();
		VadiNoktalari n = VadiNoktalari.get(server);
		java.util.List<VadiNoktalari.KampNoktasi> liste = new java.util.ArrayList<>();
		for (VadiNoktalari.KampNoktasi k : n.kamplar()) {
			VadiNoktalari.KampNoktasi kopya = new VadiNoktalari.KampNoktasi(k.tur, k.x, k.z);
			kopya.y = k.y;
			liste.add(kopya);
		}
		if (liste.isEmpty()) {
			ctx.getSource().sendFailure(Component.translatable("sampiyonlar.vadi.kamp_yok"));
			return 0;
		}
		VadiNoktalari.KampNoktasi en = null;
		double enUzak = Double.MAX_VALUE;
		for (VadiNoktalari.KampNoktasi k : liste) {
			double d = (k.x - p.getX()) * (k.x - p.getX()) + (k.z - p.getZ()) * (k.z - p.getZ());
			if (d < enUzak) {
				enUzak = d;
				en = k;
			}
		}
		double eskiX = en.x, eskiZ = en.z;
		en.x = Math.round(p.getX() * 2) / 2.0;
		en.z = Math.round(p.getZ() * 2) / 2.0;
		en.y = Math.floor(p.getY());
		// kamplar() dünya koordinatı döndürür; alana yerel yazılır
		java.util.List<VadiNoktalari.KampNoktasi> yerel = new java.util.ArrayList<>();
		for (VadiNoktalari.KampNoktasi k : liste) {
			VadiNoktalari.KampNoktasi c = new VadiNoktalari.KampNoktasi(k.tur, k.x - n.kx, k.z - n.kz);
			if (k.y != null) c.y = k.y - n.ky;
			yerel.add(c);
		}
		n.kamplar = yerel;
		VadiNoktalari.kaydet(server, n);
		Orman.kampTasi(en.tur, eskiX, eskiZ, new net.minecraft.world.phys.Vec3(en.x, en.y, en.z));
		String tur = en.tur;
		double kayma = Math.sqrt(enUzak), yx = en.x, yz = en.z;
		ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.vadi.kamp_tasindi", tur, String.format("%.1f", eskiX), String.format("%.1f", eskiZ),
				String.format("%.1f", yx), String.format("%.1f", yz), String.format("%.1f", kayma)), true);
		return 1;
	}

	private static int kampListe(CommandContext<CommandSourceStack> ctx) {
		MinecraftServer server = ctx.getSource().getServer();
		var src = ctx.getSource();
		net.minecraft.network.chat.MutableComponent sb = Component.translatable("sampiyonlar.vadi.kamplar");
		for (VadiNoktalari.KampNoktasi k : VadiNoktalari.get(server).kamplar()) {
			sb.append(String.format("\n  %s  (%.1f, %.1f)", k.tur, k.x, k.z));
			if (src.getEntity() != null) {
				double d = Math.sqrt(Math.pow(k.x - src.getPosition().x, 2) + Math.pow(k.z - src.getPosition().z, 2));
				sb.append(Component.translatable("sampiyonlar.vadi.kamp_uzaklik", String.format("%.0f", d)));
			}
		}
		sb.append("\n").append(Component.translatable("sampiyonlar.vadi.kamp_ipucu"));
		src.sendSuccess(() -> sb, false);
		return 1;
	}

	private static int durum(CommandContext<CommandSourceStack> ctx) {
		MinecraftServer server = ctx.getSource().getServer();
		VadiNoktalari n = VadiNoktalari.get(server);
		int mavi = 0, kirmizi = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (Takimlar.MAVI.equals(Takimlar.takimi(p))) mavi++;
			else kirmizi++;
		}
		Component metin = Component.translatable(HaritaTanimi.hazir().metin("sampiyonlar.vadi.durum"), Mac.asama(), mavi, kirmizi,
				Component.translatable(n.hazir() ? "sampiyonlar.vadi.us_ayarli" : "sampiyonlar.vadi.us_ayarsiz"), Ayarlar.get().macHedefOldurme);
		ctx.getSource().sendSuccess(() -> metin, false);
		return 1;
	}

	private static int katil(CommandContext<CommandSourceStack> ctx, String takim) throws CommandSyntaxException {
		return sonuc(ctx, Lobi.katil(ctx.getSource().getPlayerOrException(), takim)); // takım başına 5 (botlar dahil)
	}

	private static int ayril(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		String hata = Lobi.ayril(ctx.getSource().getPlayerOrException());
		if (hata == null) ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.komut.takimdan_ciktin2"), false);
		return sonuc(ctx, hata);
	}

	/** Hata kodu varsa gönderir (0), yoksa 1. */
	private static int sonuc(CommandContext<CommandSourceStack> ctx, String hata) {
		if (hata == null) return 1;
		ctx.getSource().sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
		return 0;
	}

	/** /vadi git: maç dışında haritanın mavi üssüne ışınlar; geldiği yer /vadi don için kaydedilir. */
	private static int git(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer p = ctx.getSource().getPlayerOrException();
		MinecraftServer server = ctx.getSource().getServer();
		VadiNoktalari n = VadiNoktalari.get(server);
		if (Mac.mactaMi(p)) {
			ctx.getSource().sendFailure(Component.translatable("sampiyonlar.vadi.macta_olmaz"));
			return 0;
		}
		if (!n.hazir()) {
			ctx.getSource().sendFailure(Component.translatable("sampiyonlar.vadi.harita_yok"));
			return 0;
		}
		net.minecraft.server.level.ServerLevel level = VadiNoktalari.seviye(server);
		// Dönüş yeri: ayrı boyut ve gerçek dünyaya yerleşim (alanın dışındaysa; sınır halkası yürüyerek çıkmayı kapatır).
		// Eski, elle ana dünyaya işaretli harita: girisKaydet "içeride" sayar, kayıt yok (eskisi gibi)
		VadiBoyutu.girisKaydet(p, level);
		VadiNoktalari.Us m = n.us(Takimlar.MAVI); // dünya koordinatı (yerleşimde kökenle çevrilmiş)
		p.teleportTo(level, m.x, VadiNoktalari.guvenliY(level, m.x, m.y, m.z), m.z, java.util.Set.of(), m.yaw, 0, true);
		ctx.getSource().sendSuccess(() -> Component.translatable(n.tanim().metin(p.hasAttached(VadiBoyutu.DONUS) ? "sampiyonlar.vadi.geldin_don" : "sampiyonlar.vadi.geldin")), false);
		return 1;
	}

	/** /vadi don: vadiye girmeden önceki yere (maç dışında). */
	private static int don(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer p = ctx.getSource().getPlayerOrException();
		if (Mac.mactaMi(p)) {
			ctx.getSource().sendFailure(Component.translatable("sampiyonlar.vadi.macta_donulmez"));
			return 0;
		}
		if (!VadiBoyutu.don(p) && !com.kuzencraft.sampiyonlar.mac.yerlesim.VadiGirisi.disariCikar(p)) {
			ctx.getSource().sendFailure(Component.translatable("sampiyonlar.vadi.donus_yok"));
			return 0;
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.vadi.dondun"), false);
		return 1;
	}

	private static int nokta(CommandContext<CommandSourceStack> ctx, String takim) throws CommandSyntaxException {
		ServerPlayer p = ctx.getSource().getPlayerOrException();
		MinecraftServer server = ctx.getSource().getServer();
		VadiNoktalari n = VadiNoktalari.get(server);
		VadiNoktalari.Us us = new VadiNoktalari.Us(p.getX(), p.getY(), p.getZ(), p.getYRot());
		if (n.yerlestirildi) {
			// Yerleştirilmiş Vadi: nokta yerele çevrilip yazılır, boyut ve köken kalır (yalnız yerleşimin dünyasında)
			if (!p.level().dimension().identifier().toString().equals(n.boyut)) {
				ctx.getSource().sendFailure(Component.translatable("sampiyonlar.yerlesim.nokta_baska_dunya", n.boyut));
				return 0;
			}
			VadiNoktalari.Us yerel = n.yerele(us);
			if (Takimlar.MAVI.equals(takim)) n.mavi = yerel;
			else n.kirmizi = yerel;
		} else {
			if (Takimlar.MAVI.equals(takim)) n.mavi = us;
			else n.kirmizi = us;
			// Üs bulunduğun boyuta ayarlanır (ana dünya = null: eski haritalar gibi)
			n.boyut = p.level() == server.overworld() ? null : p.level().dimension().identifier().toString();
		}
		VadiNoktalari.kaydet(server, n);
		ctx.getSource().sendSuccess(() -> Component.translatable(Takimlar.MAVI.equals(takim) ? "sampiyonlar.vadi.mavi_us" : "sampiyonlar.vadi.kirmizi_us",
				(int) us.x, (int) us.y, (int) us.z), true);
		return 1;
	}
}
