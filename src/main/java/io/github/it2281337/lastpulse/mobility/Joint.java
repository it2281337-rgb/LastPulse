package io.github.it2281337.lastpulse.mobility;

/** One damped angular degree of freedom, integrated once per game tick. */
public final class Joint {
    private float previous, angle, velocity;

    public void step(double impulse, boolean rigid, boolean contact) {
        previous = angle;
        double force = Double.isFinite(impulse) ? Math.clamp(impulse, -.45, .45) : 0;
        velocity = (float)((velocity + force * (rigid ? .35 : 1)
                - angle * (rigid ? .42 : .19)) * (contact ? .52 : .78));
        angle = Math.clamp(angle + velocity, contact ? -.07f : -.72f, .72f);
        if (angle <= -.07f && contact && velocity < 0) velocity = 0;
    }

    public float sample(float partial) {
        return previous + (angle - previous) * Math.clamp(partial, 0f, 1f);
    }
}
