package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Paralı Gözcü (LoL Rift Herald Mercenary): Gözcü Gözü'yle çağrılır, en yakın koridordan rakip nexusa yürür; minyon ve
 * yapılara saldırır (şampiyonlara değil), vuruşu kendi anlık canının %1.75'i ek fiziksel. Bir yapıya yaklaşınca 2.5 sn
 * hazırlanıp atılır: 3000 gerçek hasar (her sonraki atılış %66.67'si), anlık canının %66'sını kaybeder, çarpma yerindeki
 * rakip şampiyonlara %200 SG ve itme. Sırtındaki göz savaş başında ve 3 sn'de bir açılır; arkadan gelen şampiyon vuruşu en
 * yüksek canının %40'ı gerçek hasar vurur. Vuruşları öndeki rakip minyonları iter. Değerler {@code epik.gozcu.parali}.
 * <p><b>Binici (rodeo)</b>: dost şampiyon sağ tıklayınca 0.75 sn sonra sırtına biner (gerçek Minecraft binmesi, at gibi:
 * istemci Gözcü'nün konumunu yumuşatır, kamera titremez; noSave engeli {@code mixin/GozcuBinmeMixin}); Gözcü 12.5 sn
 * boyunca binicinin baktığı yöne (LoL'de imleç) koşar (hız 150 → 5 sn'de 600, rakip yapıya yönelince %75 fazla, en çok 1050; ilk 3 sn hızlı döner, sonra
 * her 2 sn'de dönüşü azalır). Çarptığı rakip şampiyonlara 250 gerçek hasar + 1 sn havaya kaldırma ve sersemletme. Rakip
 * yapıya çarpınca atılış hasarı, binicisine 4 sn 550 kalkan ve 5 (+ Larva Dokunuşu yükü) kıymık; duvara çarpınca ya da
 * süre bitince durur. Gözcü anlık canının %66'sını (duvarda %13.2) kaybeder, binici 200 (yapıda 700) + menzilinin %75'i
 * kadar geriye atılır; Gözcü sonra en yakın koridora geçip ileri (rakibe) yürür. Bir kez binildikten sonra Gözcü bir
 * rakip kulenin yıkılmasına yardım edene (o kuleye vurmuş olana) kadar binilemez; kule yıkılınca yeniden binilir (wiki).
 */
public class GozcuParali extends Minyon {
	public UUID cagiran;
	private double lolHiz;
	private int atilmaSayisi;
	private final Set<UUID> vurulanYapilar = new HashSet<>();
	/** Hasar verdiği rakip yapılar (vuruş ya da atılış): bunlardan bir kule yıkılınca yeniden binilebilir. */
	private final Set<UUID> yardimYapilar = new HashSet<>();
	private LivingEntity atilmaHedefi;
	private int atilmaZamani = -1;
	private boolean gozAcik;
	private int gozSonAcilis = -100000, sonSavas = -100000;
	private boolean gozHasari;
	/** Rodeo: binebilir mi, binici, binme anı / koşu başı, koşu yönü, çarptığı şampiyonlar. */
	private boolean rodeoHazir = true;
	private UUID binici;
	private int binmeZamani = -1, kosuBasi = -1;
	private Vec3 kosuYonu = Vec3.ZERO;
	private final Set<UUID> carpilan = new HashSet<>();

	public GozcuParali(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
	}

	private static JsonObject veri() {
		return LolVeri.epik().getAsJsonObject("gozcu").getAsJsonObject("parali");
	}

	/** {@code kur} sonrası: seviyeye göre istatistikler. */
	void paraliKur(int seviye) {
		JsonObject p = veri(), g = LolVeri.epik().getAsJsonObject("gozcu");
		int en = g.get("enAzSeviye").getAsInt();
		int s = Math.max(en, Math.min(18, seviye));
		double oran = (s - en) / (double) (18 - en);
		lolHiz = p.get("hiz").getAsDouble();
		ozelKur(ara(p, "can", oran), ara(p, "sg", oran), ara(g, "zirh", oran), ara(g, "buyuDirenci", oran),
				p.get("menzil").getAsDouble() + 110, p.get("saldiriHizi").getAsDouble());
		getAttribute(Attributes.SCALE).setBaseValue(1.1);
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
	}

	private static double ara(JsonObject o, String ad, double oran) {
		var a = o.getAsJsonArray(ad);
		return a.get(0).getAsDouble() + (a.get(1).getAsDouble() - a.get(0).getAsDouble()) * oran;
	}

	@Override
	public double lolHiz() {
		return lolHiz > 0 ? lolHiz : super.lolHiz();
	}

	@Override
	protected boolean sampiyonaSaldirir() {
		return false;
	}

	@Override
	public double saldiriHasari(LivingEntity e) {
		if (e instanceof VadiYapisi || e instanceof Nexus) yardimYapilar.add(e.getUUID());
		vurusItmesi(e);
		return super.saldiriHasari(e) + getHealth() * veri().get("anlikCan").getAsDouble();
	}

	/** Vuruşları öndeki bütün rakip minyonları geri iter (wiki: "knock back all enemy minions in front of her"). */
	private void vurusItmesi(LivingEntity hedef) {
		if (!(level() instanceof ServerLevel level)) return;
		JsonObject i = veri().getAsJsonObject("itme");
		Vec3 on = EjderBolgesi.yatay(hedef.position().subtract(position()));
		if (on.lengthSqr() < 1.0E-4) on = yatayBakis();
		double r = LolVeri.blok(i.get("menzil").getAsDouble()) + getBbWidth() / 2, yari = Math.toRadians(i.get("aci").getAsDouble()) / 2;
		for (Minyon m : level.getEntitiesOfClass(Minyon.class, getBoundingBox().inflate(r), x -> x.isAlive() && x != this)) {
			if (takim().equals(m.takim()) || m instanceof GozcuParali || yatayMesafe(m) > r) continue;
			Vec3 d = EjderBolgesi.yatay(m.position().subtract(position()));
			if (d.lengthSqr() > 1.0E-4 && Math.acos(Math.max(-1, Math.min(1, d.dot(on)))) > yari) continue;
			Hareket.it(m, position(), i.get("guc").getAsDouble());
		}
	}

	public int atilmaSayisi() {
		return atilmaSayisi;
	}

	public boolean gozAcik() {
		return gozAcik;
	}

	public boolean hazirlaniyor() {
		return atilmaZamani >= 0;
	}

	// --- Rodeo (Gözcü binicisi) --------------------------------------------------------------------------------

	private static JsonObject rodeo() {
		return veri().getAsJsonObject("rodeo");
	}

	public boolean rodeoHazir() {
		return rodeoHazir;
	}

	/** Koşu sürüyor mu (binici sırtında)? */
	public boolean kosuyor() {
		return kosuBasi >= 0;
	}

	public UUID binici() {
		return binici;
	}

	@Override
	protected InteractionResult mobInteract(Player oyuncu, InteractionHand el) {
		if (oyuncu instanceof ServerPlayer p && binebilir(p)) {
			bin(p);
			return InteractionResult.SUCCESS_SERVER;
		}
		// LoL: kullanılamazken denemek "beklemede" der; burada nedeni söylenir
		if (oyuncu instanceof ServerPlayer p && !rodeoHazir && binici == null && Mac.katilimciMi(p) && takim().equals(Takimlar.takimi(p))) {
			p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("sampiyonlar.gozcu.binilemez")
					.withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
			return InteractionResult.SUCCESS_SERVER;
		}
		return super.mobInteract(oyuncu, el);
	}

	/** Bu dost şampiyon şu an binebilir mi? (yapıyla savaşırken, kontrol altındayken ya da ölüyken olmaz) */
	public boolean binebilir(ServerPlayer p) {
		if (!rodeoHazir || binici != null || atilmaZamani >= 0 || !isAlive()) return false;
		if (!Mac.katilimciMi(p) || Mac.oluMu(p) || !takim().equals(Takimlar.takimi(p))) return false;
		if (hedef() instanceof VadiYapisi || hedef() instanceof Nexus) return false;
		return !KitleKontrol.sersemMi(p) && !KitleKontrol.kokluMu(p) && !KitleKontrol.havadaMi(p) && !KitleKontrol.bastirildiMi(p);
	}

	/** Binme başlar: 0.75 sn hazırlık, binici Gözcü'ye sıçrar. (Testler de çağırır.) */
	public void bin(ServerPlayer p) {
		binici = p.getUUID();
		rodeoHazir = false;
		binmeZamani = Mac.oyunSuresi() + (int) Math.round(rodeo().get("hazirlik").getAsDouble() * 20);
		getNavigation().stop();
		Hareket.atil(p, position(), 1.2, 15, null, null);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.HORSE_SADDLE.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	private ServerPlayer biniciOyuncu(ServerLevel level) {
		return binici == null ? null : level.getServer().getPlayerList().getPlayer(binici);
	}

	/** Koşu hızı (LoL birimi/sn): 150'den 5 sn'de üstel olarak 600'e; rakip yapıya yönelince %75 fazla (en çok 1050). */
	private double kosuHizi(ServerLevel level, double sn) {
		JsonObject r = rodeo();
		double bas = r.get("hizBaslangic").getAsDouble(), son = r.get("hizSon").getAsDouble(), t = r.get("hizlanma").getAsDouble();
		double hiz = sn >= t ? son : bas * Math.pow(son / bas, sn / t);
		LivingEntity y = enYakinRakipYapi(level);
		if (y != null) {
			Vec3 d = EjderBolgesi.yatay(y.position().subtract(position()));
			if (d.dot(kosuYonu) >= Math.cos(Math.toRadians(r.get("yapiAcisi").getAsDouble()))) {
				hiz = Math.min(r.get("hizEnFazla").getAsDouble(), hiz * (1 + r.get("yapiHizi").getAsDouble()));
			}
		}
		return hiz;
	}

	private LivingEntity enYakinRakipYapi(ServerLevel level) {
		LivingEntity en = null;
		for (LivingEntity y : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(64, 8, 64),
				e -> e.isAlive() && (e instanceof VadiYapisi || e instanceof Nexus))) {
			boolean dost = y instanceof VadiYapisi v ? takim().equals(v.takim()) : y.getTeam() == null || takim().equals(y.getTeam().getName());
			if (dost || ((com.kuzencraft.sampiyonlar.champion.Yapi) y).korunuyor()) continue;
			if (en == null || y.distanceToSqr(this) < en.distanceToSqr(this)) en = y;
		}
		return en;
	}

	/** Dönüş hızı (derece/sn): ilk 3 sn yüksek, sonra her 2 sn'de bir azalır. */
	private double donusHizi(double sn) {
		JsonObject r = rodeo();
		if (sn < r.get("hizliDonus").getAsDouble()) return r.get("donusIlk").getAsDouble();
		int adim = 1 + (int) ((sn - r.get("hizliDonus").getAsDouble()) / r.get("donusAzalmaAraligi").getAsDouble());
		return Math.max(r.get("donusEnAz").getAsDouble(), r.get("donus").getAsDouble() * Math.pow(r.get("donusAzalma").getAsDouble(), adim - 1));
	}

	/** Rodeo tick'i: hazırlık → koşu. @return true ise normal yapay zekâ bu tick çalışmaz */
	private boolean rodeoTick(ServerLevel level) {
		if (binici == null) return false;
		ServerPlayer p = biniciOyuncu(level);
		int simdi = Mac.oyunSuresi();
		if (p == null || Mac.oluMu(p) || !p.isAlive()) {
			kosuBitir(level, null, false, false);
			return false;
		}
		getNavigation().stop();
		if (binmeZamani >= 0) {
			if (simdi < binmeZamani) return true;
			binmeZamani = -1;
			// Gerçek binme: konum sunucuda, istemci Gözcü'yü (ve sırtındaki biniciyi) at gibi yumuşak çizer
			p.startRiding(this, true, true);
			kosuBasi = simdi;
			kosuYonu = EjderBolgesi.yatay(p.getLookAngle());
			if (kosuYonu.lengthSqr() < 1.0E-4) kosuYonu = EjderBolgesi.yatay(getViewVector(1.0F));
			carpilan.clear();
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.2F, 1.0F);
		}
		JsonObject r = rodeo();
		double sn = (simdi - kosuBasi) / 20.0;
		if (sn >= r.get("sure").getAsDouble()) {
			kosuBitir(level, p, false, false);
			return true;
		}
		// Binicinin baktığı yöne dön (sınırlı dönüş hızı)
		Vec3 ist = EjderBolgesi.yatay(p.getLookAngle());
		if (ist.lengthSqr() > 1.0E-4) {
			double a0 = Math.atan2(kosuYonu.z, kosuYonu.x), a1 = Math.atan2(ist.z, ist.x);
			double fark = Math.atan2(Math.sin(a1 - a0), Math.cos(a1 - a0));
			double azami = Math.toRadians(donusHizi(sn)) / 20;
			double a = a0 + Math.max(-azami, Math.min(azami, fark));
			kosuYonu = new Vec3(Math.cos(a), 0, Math.sin(a));
		}
		double blokTick = LolVeri.blok(kosuHizi(level, sn)) / 20;
		setYRot((float) Math.toDegrees(Math.atan2(-kosuYonu.x, kosuYonu.z)));
		yBodyRot = getYRot();
		yHeadRot = getYRot();
		setDeltaMovement(kosuYonu.x * blokTick, getDeltaMovement().y, kosuYonu.z * blokTick);
		sirttaTut(p);
		// Vanilla "inmek için Shift" yazısının (burada inilmez) üstüne: nasıl yönlendirileceği
		if (simdi - kosuBasi == 2) {
			p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("sampiyonlar.gozcu.surus")
					.withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
		}
		if (tickCount % 2 == 0) level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 2, 0.3, 0.1, 0.3, 0.01);
		// Çarptığı rakip şampiyonlar: 250 gerçek + havaya kaldırma ve sersemletme
		double cr = LolVeri.blok(r.get("carpmaYaricap").getAsDouble()) + getBbWidth() / 2;
		for (ServerPlayer o : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(cr), x -> Mac.katilimciMi(x) && !Mac.oluMu(x))) {
			if (takim().equals(Takimlar.takimi(o)) || carpilan.contains(o.getUUID()) || o.distanceTo(this) > cr) continue;
			carpilan.add(o.getUUID());
			Hasar.birimden(this, o, r.get("hasar").getAsDouble(), Hasar.Tur.GERCEK);
			int kk = (int) Math.round(r.get("kontrol").getAsDouble() * 20);
			KitleKontrol.havayaKaldir(o, kk, 1.2);
			KitleKontrol.sersemlet(o, kk);
			level.playSound(null, o.getX(), o.getY(), o.getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 1.0F, 1.0F);
		}
		// Rakip yapıya çarptı mı?
		LivingEntity y = enYakinRakipYapi(level);
		if (y != null && Math.max(0, yatayMesafe(y) - y.getBbWidth() / 2 - getBbWidth() / 2) <= LolVeri.blok(r.get("yapiCarpma").getAsDouble())) {
			kosuBitir(level, p, true, false, y);
			return true;
		}
		// Duvara çarptı mı? (ilk tick'lerde değil) V25.09: yapının sıçrama menzilindeyken duvara çarparsa yapıya atılır
		if (sn > 0.25 && horizontalCollision) {
			if (y != null && !vurulanYapilar.contains(y.getUUID())
					&& Math.max(0, yatayMesafe(y) - y.getBbWidth() / 2) <= LolVeri.blok(veri().getAsJsonObject("atilma").get("menzil").getAsDouble())) {
				Vec3 d = EjderBolgesi.yatay(y.position().subtract(position()));
				Vec3 var = y.position().subtract(d.scale(y.getBbWidth() / 2 + getBbWidth() / 2 + 0.3));
				for (int i = 0; i <= 10; i++) {
					Vec3 n = position().lerp(var, i / 10.0);
					level.sendParticles(ParticleTypes.CLOUD, n.x, n.y + 0.5, n.z, 2, 0.2, 0.2, 0.2, 0);
				}
				if (d.lengthSqr() > 1.0E-4) kosuYonu = d;
				teleportTo(var.x, getY(), var.z);
				kosuBitir(level, p, true, false, y);
			} else {
				kosuBitir(level, p, false, true);
			}
			return true;
		}
		return true;
	}

	/**
	 * Binici sırtta kalsın: vanilla binme konumu her tick Gözcü'yle taşır (eski sürümdeki her tick ışınlama kamerayı
	 * titretiyordu). Bir şey indirdiyse geri bindir.
	 */
	private void sirttaTut(ServerPlayer p) {
		if (p.getVehicle() != this) p.startRiding(this, true, true);
		p.resetFallDistance();
		// Ayrılmış sunucu (allow-flight=false): 0.37.0'da binici sırtta havada sayıldığı için "Flying is not enabled" ile
		// atılıyordu. Binek yolcusu vanilla'da bu denetimden muaf; yine de sürüş boyunca sayaç sıfırlanır.
		p.connection.resetFlyingTicks();
	}

	/** Binici şu an sırtta mı (koşu sürüyor ve binici bu oyuncu)? */
	public boolean sirtta(ServerPlayer p) {
		return kosuBasi >= 0 && p.getUUID().equals(binici) && p.getVehicle() == this;
	}

	private double yatayMesafe(LivingEntity e) {
		double dx = e.getX() - getX(), dz = e.getZ() - getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	private void kosuBitir(ServerLevel level, ServerPlayer p, boolean yapi, boolean duvar) {
		kosuBitir(level, p, yapi, duvar, null);
	}

	/** Koşu biter: can kaybı, binici iner ve geriye atılır; yapıya çarptıysa atılış hasarı, kalkan, kıymıklar. */
	private void kosuBitir(ServerLevel level, ServerPlayer p, boolean yapi, boolean duvar, LivingEntity hedefYapi) {
		boolean kostu = kosuBasi >= 0;
		binici = null;
		binmeZamani = -1;
		kosuBasi = -1;
		setDeltaMovement(Vec3.ZERO);
		ejectPassengers();
		if (kostu) koridoraYerles(level);
		if (p == null || !kostu) return;
		JsonObject r = rodeo();
		if (yapi && hedefYapi != null) {
			// Atılış: yapıya 3000 gerçek (azalarak); %66 can kaybı aşağıda
			JsonObject at = veri().getAsJsonObject("atilma");
			double hasar = at.get("hasar").getAsDouble() * Math.pow(at.get("azalma").getAsDouble(), atilmaSayisi);
			atilmaSayisi++;
			vurulanYapilar.add(hedefYapi.getUUID());
			yardimYapilar.add(hedefYapi.getUUID());
			Larvalar.gercekYapiHasari(this, hedefYapi, hasar);
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
			Destek.kalkan(p, (float) r.get("kalkan").getAsDouble(), (int) Math.round(r.get("kalkanSure").getAsDouble() * 20), "gozcu_rodeo");
			int adet = r.get("kiymik").getAsInt() + Larvalar.yuk(takim());
			for (int i = 0; i < adet; i++) Larvalar.kiymikDogur(p, position());
		}
		double kayip = duvar ? r.get("duvarCanKaybi").getAsDouble() : veri().getAsJsonObject("atilma").get("canKaybi").getAsDouble();
		setHealth((float) Math.max(1, getHealth() * (1 - kayip)));
		// Binici: Gözcü'nün arkasına doğru 200 (yapıda 700) + menzilinin %75'i
		var st = Hasar.statlar(p);
		double menzil = st == null ? 0 : st.menzilBlok();
		double mesafe = LolVeri.blok(yapi ? r.get("yapiAtilma").getAsDouble() : r.get("atilma").getAsDouble()) + menzil * r.get("menzilOrani").getAsDouble();
		Vec3 geri = position().subtract(kosuYonu.scale(mesafe + getBbWidth() / 2));
		Hareket.atil(p, geri, 1.5, 20, null, null);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0F, 1.3F);
	}

	/**
	 * Koşudan sonra LoL'deki varsayılan davranış: en yakın koridora geç ve oradan ileri (rakip nexusa) it. Eskiden çağrıldığı
	 * koridorun yolunda kaldığı için sürüldüğü yerden kendi üssüne doğru geri yürüyordu.
	 */
	private void koridoraYerles(ServerLevel level) {
		String k = Larvalar.enYakinKoridor(level.getServer(), position());
		if (k == null) return;
		koridor = k;
		yolaYerles(Larvalar.takimYolu(level.getServer(), k, takim()));
	}

	/** Bir rakip kule yıkıldı: Gözcü ona vurduysa yeniden binilebilir (wiki: "assisted in destroying an enemy turret"). */
	void kuleYikildi(VadiYapisi kule) {
		if (rodeoHazir || !isAlive() || !yardimYapilar.contains(kule.getUUID()) || takim().equals(kule.takim())) return;
		rodeoHazir = true;
		if (level() instanceof ServerLevel l) {
			net.minecraft.network.chat.Component m = net.minecraft.network.chat.Component.translatable("sampiyonlar.gozcu.binilir")
					.withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE);
			for (ServerPlayer o : Mac.katilimcilar(l.getServer())) {
				if (takim().equals(Takimlar.takimi(o))) o.sendSystemMessage(m);
			}
			l.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() + 0.3, getZ(), 12, 0.5, 0.3, 0.5, 0);
		}
	}

	/** Koşu yönü (yatay birim vektör; testler: bakışla dönüyor mu). */
	public Vec3 kosuYonu() {
		return kosuYonu;
	}

	/** Testler için: koşuyu çarpmadan bitir (binici iner). */
	public void kosuBitirTest() {
		if (level() instanceof ServerLevel l) kosuBitir(l, biniciOyuncu(l), false, false);
	}

	/** Testler için: rodeo kullanılabilir mi (yeniden binme denetimi için). */
	public void rodeoHazirTest(boolean b) {
		rodeoHazir = b;
	}

	/** Testler için: koşu yönünü ve başlangıcını hemen ver (hazırlığı atla). */
	public void kosuTest(ServerPlayer p, Vec3 yon) {
		binici = p.getUUID();
		rodeoHazir = false;
		binmeZamani = Mac.oyunSuresi();
		kosuYonu = EjderBolgesi.yatay(yon);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		int simdi = Mac.oyunSuresi();
		JsonObject p = veri(), at = p.getAsJsonObject("atilma");
		// Göz: savaşta 3 sn'de bir açılır
		if (hedef() != null) sonSavas = simdi;
		if (!gozAcik && simdi - sonSavas < 60 && simdi - gozSonAcilis >= p.getAsJsonObject("goz").get("ara").getAsDouble() * 20) {
			gozAcik = true;
			gozSonAcilis = simdi;
		}
		if (gozAcik && tickCount % 10 == 0) {
			Vec3 arka = position().subtract(yatayBakis().scale(getBbWidth() * 0.6)).add(0, getBbHeight() * 0.8, 0);
			level.sendParticles(ParticleTypes.END_ROD, arka.x, arka.y, arka.z, 1, 0.05, 0.05, 0.05, 0);
		}
		// Rodeo: binici sırtındayken Gözcü onun yönünde koşar
		if (rodeoTick(level)) return;
		// Atılma hazırlığı: yerinde durur
		if (atilmaZamani >= 0) {
			getNavigation().stop();
			if (atilmaHedefi != null) getLookControl().setLookAt(atilmaHedefi, 30, 30);
			if (tickCount % 4 == 0) level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + getBbHeight(), getZ(), 1, 0.2, 0.2, 0.2, 0);
			if (simdi >= atilmaZamani) atil(level);
			return;
		}
		super.customServerAiStep(level);
		LivingEntity h = hedef();
		if ((h instanceof VadiYapisi || h instanceof Nexus) && h.isAlive() && !vurulanYapilar.contains(h.getUUID())
				&& Math.max(0, distanceTo(h) - h.getBbWidth() / 2) <= LolVeri.blok(at.get("menzil").getAsDouble())) {
			atilmaHedefi = h;
			atilmaZamani = simdi + (int) Math.round(at.get("hazirlik").getAsDouble() * 20);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0F, 1.2F);
		}
	}

	private Vec3 yatayBakis() {
		Vec3 b = getViewVector(1.0F);
		return EjderBolgesi.yatay(b);
	}

	/** Yapıya atılır: 3000 gerçek (azalarak), %66 can kaybı, çarpma yerindeki rakip şampiyonlara %200 SG. */
	private void atil(ServerLevel level) {
		LivingEntity y = atilmaHedefi;
		atilmaZamani = -1;
		atilmaHedefi = null;
		if (y == null || !y.isAlive()) return;
		JsonObject at = veri().getAsJsonObject("atilma");
		vurulanYapilar.add(y.getUUID());
		Vec3 d = EjderBolgesi.yatay(y.position().subtract(position()));
		Vec3 var = y.position().subtract(d.scale(y.getBbWidth() / 2 + getBbWidth() / 2 + 0.3));
		for (int i = 0; i <= 10; i++) {
			Vec3 n = position().lerp(var, i / 10.0);
			level.sendParticles(ParticleTypes.CLOUD, n.x, n.y + 0.5, n.z, 2, 0.2, 0.2, 0.2, 0);
		}
		teleportTo(var.x, getY(), var.z);
		double hasar = at.get("hasar").getAsDouble() * Math.pow(at.get("azalma").getAsDouble(), atilmaSayisi);
		atilmaSayisi++;
		yardimYapilar.add(y.getUUID());
		float once = y.getHealth();
		Larvalar.gercekYapiHasari(this, y, hasar);
		if (y.getHealth() < once) setHealth((float) Math.max(1, getHealth() * (1 - at.get("canKaybi").getAsDouble())));
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, var.x, var.y + 1, var.z, 1, 0, 0, 0, 0);
		level.playSound(null, var.x, var.y, var.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
		double r = LolVeri.blok(at.get("carpmaYaricap").getAsDouble());
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r), x -> Mac.katilimciMi(x) && !Mac.oluMu(x))) {
			if (takim().equals(Takimlar.takimi(p)) || p.distanceTo(this) > r + getBbWidth() / 2) continue;
			Hasar.birimden(this, p, sg() * at.get("sg").getAsDouble(), false);
			Hareket.it(p, position(), 0.6);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		boolean otomatik = Hasar.otomatikAktif() && !Hasar.procAktif();
		boolean sonuc = super.hurtServer(level, kaynak, hasar);
		if (sonuc) sonSavas = Mac.oyunSuresi();
		// Göz: arkadan gelen şampiyon vuruşu en yüksek canın %40'ı gerçek
		if (sonuc && !gozHasari && gozAcik && otomatik && isAlive() && kaynak.getEntity() instanceof ServerPlayer p) {
			Vec3 d = p.position().subtract(position());
			if (d.x * yatayBakis().x + d.z * yatayBakis().z < 0) {
				gozAcik = false;
				gozHasari = true;
				try {
					Hasar.procHasar(p, this, getMaxHealth() * veri().getAsJsonObject("goz").get("hasar").getAsDouble(), Hasar.Tur.GERCEK);
				} finally {
					gozHasari = false;
				}
				level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() * 0.8, getZ(), 15, 0.3, 0.3, 0.3, 0.2);
			}
		}
		return sonuc;
	}

	@Override
	protected void olunce(DamageSource kaynak) {
		// Koşu ortasında öldü: binici olduğu yerde iner (atılmadan)
		if (level() instanceof ServerLevel l) {
			ServerPlayer b = biniciOyuncu(l);
			kosuBasi = -1;
			kosuBitir(l, b, false, false);
		}
		if (kaynak.getEntity() instanceof ServerPlayer p && Mac.katilimciMi(p)) Dukkan.altinVer(p, veri().get("altin").getAsInt(), Dukkan.bas(this));
		Gozcu.paraliOldu(this);
	}
}
