package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * LoL ölçeği ile Minecraft ölçeği arasındaki köprü:
 * <ul>
 *   <li>Şampiyon oyuncuya vanilla bir kaynaktan (zombi, düşme, lav...) gelen hasar {@link Hasar#VANILLA_OLCEK} ile çarpılır.</li>
 *   <li>Bir şampiyonun bizim hattımız dışından (ör. yay) LoL ölçekli bir hedefe (şampiyon ya da yapı) verdiği hasar iptal edilir:
 *       LoL hedeflerine sadece yetenekler ve otomatik saldırı işler.</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHasarMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$lolDisiHasar(ServerLevel level, DamageSource kaynak, float miktar, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity bu = (LivingEntity) (Object) this;
		// Maç kuruluyken kadro dışı oyuncu ile maçın birimleri arasında hasar yok (yakın dövüş, ok, iksir, evcil hayvan...)
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(kaynak.getEntity(), bu)) {
			cir.setReturnValue(false);
			return;
		}
		// Kum Saati durağanlığı: hiçbir hasar işlemez
		if (com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.durgunMu(bu) || com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(bu)
				|| com.kuzencraft.sampiyonlar.champion.Olumsuzluk.aktif(bu)) { // Olumsuzluk: Parti 14
			cir.setReturnValue(false);
			return;
		}
		if (Hasar.bizim()) return;
		// LoL'de düşme hasarı yok: maçtaki şampiyonlar vadi haritasının duvar ve yükseltilerinden düşünce can kaybetmesin
		if (kaynak.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && bu instanceof ServerPlayer sp && Hasar.statlar(sp) != null
				&& com.kuzencraft.sampiyonlar.mac.Mac.katilimciMi(sp) && com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN) {
			cir.setReturnValue(false);
			return;
		}
		boolean lolHedef = bu instanceof Yapi || bu instanceof com.kuzencraft.sampiyonlar.champion.LolBirimi || Hasar.statlar(bu) != null;
		if (lolHedef && kaynak.getEntity() instanceof ServerPlayer s && s != bu && Hasar.statlar(s) != null) {
			cir.setReturnValue(false);
		}
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float sampiyonlar$vanillaOlcek(float miktar) {
		LivingEntity bu = (LivingEntity) (Object) this;
		boolean lolBirimi = bu instanceof com.kuzencraft.sampiyonlar.champion.LolBirimi;
		if (Hasar.bizim() || !lolBirimi && (!(bu instanceof ServerPlayer) || Hasar.statlar(bu) == null)) return miktar;
		return (float) (miktar * Hasar.VANILLA_OLCEK);
	}

	/**
	 * LoL'de normal vuruş geri tepme yapmaz. Otomatik saldırı (şampiyon, minyon, kule) sırasında vanilla geri tepmesini kapat;
	 * yoksa minyon kalabalığında oyuncu sürekli savrulup kontrolü kaybediyordu. Yetenek itmeleri (Hareket) etkilenmez.
	 */
	@Inject(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$geriTepmeYok(double guc, double x, double z, DamageSource kaynak, float hasar, boolean etkiden, CallbackInfo ci) {
		// Yetenek hasarı da (süreli alanlar: Işkence Gölgesi her 0,5 sn) vanilla geri tepmeyle hedefi zıplatıyordu.
		// Şampiyon oyuncu hiçbir hasardan geri itilmez; yetenek itmeleri Hareket.hizVer ile gelir, buradan geçmez.
		if (Hasar.bizim() || hasarHareketiBozmaz((LivingEntity) (Object) this)) ci.cancel();
	}

	/**
	 * Asıl "hasar alınca yavaşlama" nedeni: vanilla {@code hurtServer} her vuruşta {@code markHurt()} → {@code syncVelocity}
	 * yapar; sunucu oyuncuya {@code ClientboundSetEntityMotionPacket} ile KENDİ bildiği hızı gönderir. Oyuncunun hareketi
	 * istemcide hesaplandığından sunucudaki hız bayattır (≈0): istemci her hasarda koşu ivmesini kaybeder. Geri tepme iptal
	 * edilse de paket gidiyordu; minyon vuruşu, yanma/kanama/zehir tikleri koşuyu sürekli kesiyordu. LoL'de hasar hareketi
	 * etkilemez: şampiyon oyuncuya hız paketi yalnız gerçek hareket etkileri (Hareket.hizVer) gönderir.
	 */
	@WrapWithCondition(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;markHurt()V"))
	private boolean sampiyonlar$hasarHiziSifirlamaz(LivingEntity bu) {
		return !Hasar.bizim() && !hasarHareketiBozmaz(bu);
	}

	/** Şampiyon oyuncu (LoL ölçekli): hasar hızını, koşusunu, ivmesini değiştirmez. */
	private static boolean hasarHareketiBozmaz(LivingEntity bu) {
		return bu instanceof ServerPlayer && Hasar.statlar(bu) != null;
	}

	/**
	 * İksir etkisi / durum etkisi: maç kuruluyken kadro dışı oyuncu (atılan iksir, uçlu ok, yeteneği) maçın birimine etki
	 * veremez; maçın birimleri de ona ({@link com.kuzencraft.sampiyonlar.mac.Izleyiciler#karisamaz}).
	 */
	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$izleyiciEtkisi(net.minecraft.world.effect.MobEffectInstance etki, net.minecraft.world.entity.Entity kaynak,
			CallbackInfoReturnable<Boolean> cir) {
		LivingEntity bu = (LivingEntity) (Object) this;
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(kaynak, bu) || com.kuzencraft.sampiyonlar.mac.Izleyiciler.baglamEngeller(bu)) {
			cir.setReturnValue(false);
		}
	}

	/** İyileşme azaltma (Tutuşturma'nın Ağır Yaraları vb.): şampiyona gelen bütün iyileşmeler azalır. */
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float sampiyonlar$iyilesmeAzaltma(float miktar) {
		LivingEntity bu = (LivingEntity) (Object) this;
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.baglamEngeller(bu)) return 0; // kadro dışı oyuncunun yeteneği maçın birimini iyileştirmez
		com.kuzencraft.sampiyonlar.stat.Statlar st = Hasar.statlar(bu);
		if (st == null) return miktar;
		// Kimya ejderhası: iyileşme gücü
		return (float) (miktar * (1 + st.bonus("iyilesmeGucu")) * (1 - Math.min(0.9, st.bonus("iyilesmeAzaltma"))));
	}
}
