// Removes the pixels whose noise is below the amount, those about to go burning: the same as DissolveShader.burn.
vec4 shade(vec2 pixel, vec4 color)
{
    float left = detail(pixel / 16.0).r - amount;
    if (amount > 0.0 && left < 0.0)
    {
        return vec4(0.0);
    }
    return amount > 0.0 && left < 0.1 ? vec4(1.0, 0.6, 0.2, color.a) : color;
}
