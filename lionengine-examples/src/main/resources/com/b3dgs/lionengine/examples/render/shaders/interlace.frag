// Fragment stage of the interlace filter of CrtExample: the rows of the other field than the one of the frame,
// counted from the top of the output, keep 1 - strength of their light.
uniform sampler2D u_source;
uniform vec2 u_outputSize;
uniform float strength;
varying vec2 v_texCoord;
varying float v_field;

void main()
{
    vec3 color = texture2D(u_source, v_texCoord).rgb;
    float row = floor((1.0 - v_texCoord.y) * u_outputSize.y);
    float dark = step(0.5, abs(mod(row, 2.0) - v_field));
    gl_FragColor = vec4(color * (1.0 - strength * dark), 1.0);
}
