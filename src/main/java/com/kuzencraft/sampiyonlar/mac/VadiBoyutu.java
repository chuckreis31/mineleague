package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;

/**
 * Sihirdar Vadisi'nin ayrı boyutu ({@code sampiyonlar:vadi}, {@code data/sampiyonlar/dimension/vadi.json}): boş (hava), mob doğmayan
 * (the_void biyomu), hep gündüz, yağmursuz bir dünya. {@code /vadi kur} haritayı buraya kurar; böylece sunucunun normal
 * dünyası hiç değişmez.
 * <p>
 * Oyuncu vadiye ışınlanırken (maç başı, {@code /vadi git}) bulunduğu yer ve oyun modu kalıcı bir eke ({@link #DONUS}) yazılır;
 * maç bitince, {@code /vadi don} ile ya da maç dışındayken sunucuya girince oraya döner. Envanter ışınlanmada değişmez.
 */
public final class VadiBoyutu {
	public static final ResourceKey<Level> ANAHTAR = ResourceKey.create(Registries.DIMENSION, Sampiyonlar.id("vadi"));

	/** Vadiye girmeden önceki yer: boyut, konum, bakış ve oyun modu. */
	public record Donus(String boyut, double x, double y, double z, float yaw, float pitch, GameType mod) {
		public static final Codec<Donus> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("boyut").forGetter(Donus::boyut),
				Codec.DOUBLE.fieldOf("x").forGetter(Donus::x),
				Codec.DOUBLE.fieldOf("y").forGetter(Donus::y),
				Codec.DOUBLE.fieldOf("z").forGetter(Donus::z),
				Codec.FLOAT.fieldOf("yaw").forGetter(Donus::yaw),
				Codec.FLOAT.fieldOf("pitch").forGetter(Donus::pitch),
				GameType.CODEC.fieldOf("mod").forGetter(Donus::mod)).apply(i, Donus::new));
	}

	/** Kalıcı (oyuncu verisine yazılır): sunucu kapansa ya da oyuncu maçta çıksa da dönüş yeri kaybolmaz. */
	public static final AttachmentType<Donus> DONUS = AttachmentRegistry.<Donus>builder()
			.persistent(Donus.CODEC)
			.copyOnDeath()
			.buildAndRegister(Sampiyonlar.id("vadi_donus"));

	/**
	 * Vadi'de yüklenen vanilla yaratıklar bir sonraki tick'te kaldırılır. Doğal doğma 0.34.2'den beri kapalı
	 * ({@code VadiDogmaMixin}), ama 0.34.1'de doğup varlık deposuna kaydedilmiş domuz/koyunlar parçalarla birlikte yüklenmeye
	 * devam ediyordu (kullanıcı ekran görüntüsü, 14 Kasım 2026). Yükleme olayının içinde kaldırmak varlık yöneticisini bozabilir.
	 */
	private static final List<Entity> KALDIRILACAK = new ArrayList<>();

	/**
	 * Girişte yapılacak ışınlama/boyut değişimi gibi işler. Fabric'in JOIN olayı sunucu oyuncuyu dünyaya tam yerleştirmeden
	 * (PlayerList.placeNewPlayer içinde, ServerLevel.addNewPlayer'dan önce) çalışır; orada boyut değiştirmek oyuncuyu iki
	 * kez takibe alır. Moonrise'da bu "Entity is already tracked" ile girişi bozar, ikinci girişte yığın kaydı eksik kalır
	 * ("chunkPlayers is null": oyuncunun etrafı hiç yüklenmez). Bu işler bir sonraki sunucu tick'inde çalışır.
	 */
	private static final List<Runnable> GIRIS_SONRASI = new ArrayList<>();

	/** Oyuncu dünyaya tam yerleştikten sonra (sonraki tick) çalıştır. */
	public static void girisSonrasi(Runnable is) {
		GIRIS_SONRASI.add(is);
	}
	/** Testler için: kaldırmayı geçici kapatır (kurulumun varlık deposunu sildiğini ayrıca ölçmek için). */
	public static boolean temizlikKapali;

	private VadiBoyutu() {}

	/** Vadi'ye ait olmayan vanilla yaratık mı? (Oyuncu değil, {@code minecraft:} türünde Mob; modun birimleri kendi türünde.) */
	public static boolean vanillaYaratik(Entity e) {
		return e instanceof Mob && "minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace());
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (!temizlikKapali && VadiAlani.ayriBoyut(level) && vanillaYaratik(e)) KALDIRILACAK.add(e);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!GIRIS_SONRASI.isEmpty()) {
				List<Runnable> isler = new ArrayList<>(GIRIS_SONRASI);
				GIRIS_SONRASI.clear();
				for (Runnable is : isler) is.run();
			}
			if (KALDIRILACAK.isEmpty()) return;
			int n = 0;
			for (Entity e : KALDIRILACAK) {
				if (e.isRemoved()) continue;
				e.ejectPassengers();
				e.discard();
				n++;
			}
			KALDIRILACAK.clear();
			if (n > 0) Sampiyonlar.LOGGER.info("Vadi: {} vanilla yaratık kaldırıldı", n);
		});
		// Maç dışındayken vadide kalmış (maçta çıkmış, sunucu maçta kapanmış) oyuncu girişte eski yerine döner
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer p = handler.getPlayer();
			girisSonrasi(() -> {
				if (!p.isRemoved() && !p.hasDisconnected() && p.hasAttached(DONUS) && !Mac.mactaMi(p)) don(p);
			});
		});
		// Vadide (maç dışı) ölüp normal dünyada doğan oyuncunun dönüş kaydı artık geçersiz
		ServerPlayerEvents.AFTER_RESPAWN.register((eski, yeni, canli) -> {
			if (!canli && yeni.hasAttached(DONUS) && !VadiAlani.icinde(yeni)) yeni.removeAttached(DONUS);
		});
	}

	/** Vadi boyutu (veri paketi yüklenmediyse null). */
	public static ServerLevel seviye(MinecraftServer server) {
		return server.getLevel(ANAHTAR);
	}

	/**
	 * Oyuncu Vadi'nin dışındaysa (ve daha önce kaydedilmemişse) bulunduğu yeri dönüş için kaydeder. Dışarısı: başka dünya ya da
	 * Vadi gerçek dünyaya yerleştirildiyse aynı dünyada alanın dışı ({@link VadiAlani}).
	 */
	public static void girisKaydet(ServerPlayer p, ServerLevel hedef) {
		boolean icerde = p.level() == hedef && (!VadiAlani.dunyasi(hedef) || VadiAlani.icinde(p));
		if (icerde || p.hasAttached(DONUS)) return;
		GameType mod = p.gameMode() == GameType.SPECTATOR && Mac.oluMu(p) ? GameType.SURVIVAL : p.gameMode();
		p.setAttached(DONUS, new Donus(p.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ(), p.getYRot(),
				p.getXRot(), mod));
	}

	/** Dönüş kaydı varsa oyuncuyu oraya (oyun moduyla) geri gönderir. @return döndü mü */
	public static boolean don(ServerPlayer p) {
		Donus d = p.getAttached(DONUS);
		if (d == null) return false;
		p.removeAttached(DONUS);
		MinecraftServer server = p.level().getServer();
		Identifier id = Identifier.tryParse(d.boyut());
		ServerLevel level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
		if (level != null) {
			p.teleportTo(level, d.x(), d.y(), d.z(), Set.of(), d.yaw(), d.pitch(), true);
		} else {
			// Eski boyut artık yok (mod kaldırılmış vb.): doğma noktasına
			p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
		}
		p.resetFallDistance();
		p.setGameMode(d.mod());
		return true;
	}

	static { MacDurumu.sunucuDurunca("VadiBoyutu", () -> { GIRIS_SONRASI.clear(); KALDIRILACAK.clear(); }); MacDurumu.kanca("VadiBoyutu.temizlikKapali", () -> temizlikKapali = false); } // sıfırlama defteri
}
