// Vertex stage of the interlace filter of CrtExample: passes the texture coordinate and the field of the frame,
// 0 on even frames and 1 on odd ones, from the frame count of the backend.
attribute vec2 a_position;
attribute vec2 a_texCoord;
uniform int u_frameCount;
varying vec2 v_texCoord;
varying float v_field;

void main()
{
    v_texCoord = a_texCoord;
    v_field = mod(float(u_frameCount), 2.0);
    gl_Position = vec4(a_position, 0.0, 1.0);
}
