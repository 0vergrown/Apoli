package dev.overgrown.apoli.client.sound;

public final class SoundFade {
    private float from = 1.0F;
    private int duration;
    private int left;

    public SoundFade(int duration) {
        this.duration = duration;
        this.left = duration;
    }

    public void hurry(int duration) {
        if (duration >= left) return;
        this.from = volume();
        this.duration = duration;
        this.left = duration;
    }

    public void tick() {
        if (left > 0) left--;
    }

    public boolean silent() {
        return left == 0;
    }

    public float volume() {
        return left == 0 ? 0.0F : from * left / duration;
    }
}
