package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements SampiyonRenderState {
	@Unique private float taklaAci;
	@Unique private float eksenX;
	@Unique private float eksenZ;
	@Unique private ModelKaydi model;
	@Unique private Klip klip;
	@Unique private float klipSaniye;
	@Unique private boolean klipAyna;
	@Unique private int bayraklar;

	@Override
	public float sampiyonlar$taklaAci() {
		return taklaAci;
	}

	@Override
	public float sampiyonlar$eksenX() {
		return eksenX;
	}

	@Override
	public float sampiyonlar$eksenZ() {
		return eksenZ;
	}

	@Override
	public void sampiyonlar$takla(float aci, float x, float z) {
		this.taklaAci = aci;
		this.eksenX = x;
		this.eksenZ = z;
	}

	@Override
	public ModelKaydi sampiyonlar$model() {
		return model;
	}

	@Override
	public void sampiyonlar$model(ModelKaydi kayit) {
		this.model = kayit;
	}

	@Override
	public Klip sampiyonlar$klip() {
		return klip;
	}

	@Override
	public float sampiyonlar$klipSaniye() {
		return klipSaniye;
	}

	@Override
	public boolean sampiyonlar$klipAyna() {
		return klipAyna;
	}

	@Override
	public void sampiyonlar$klip(Klip klip, float saniye, boolean ayna) {
		this.klip = klip;
		this.klipSaniye = saniye;
		this.klipAyna = ayna;
	}

	@Override
	public int sampiyonlar$bayraklar() {
		return bayraklar;
	}

	@Override
	public void sampiyonlar$bayraklar(int bayraklar) {
		this.bayraklar = bayraklar;
	}
}
