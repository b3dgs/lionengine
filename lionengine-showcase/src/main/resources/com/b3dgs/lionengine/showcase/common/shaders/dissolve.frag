// The picture eaten grain by grain, each grain of one color before it goes (GameShader.DISSOLVE).
vec4 shade(vec2 pixel, vec4 color)
{
    vec2 cell = floor(pixel);
    float grain = fract(52.9829189 * fract(0.06711056 * cell.x + 0.00583715 * cell.y));
    if (grain < amount)
    {
        return vec4(0.0);
    }
    float burn = min(amount, 0.2);
    return grain < amount + burn ? vec4(red, green, blue, color.a) : color;
}
