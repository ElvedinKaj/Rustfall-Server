// Rustfall 0.7.38: experimental private wearer-only vest rendering.
const float RF_NEAR_CUTOFF = 1.15; // blocks from the actual view-space camera
bool rfTagged(ivec4 pixel) {
    return pixel.a == 251 && all(equal(pixel.rgb & ivec3(7), ivec3(3,5,6)));
}
ivec4 rfPixel(sampler2D tex, ivec2 xy) {
    ivec2 hi = textureSize(tex,0) - ivec2(1);
    return ivec4(round(texelFetch(tex, clamp(xy,ivec2(0),hi),0) * 255.0));
}
bool rfSelfRig(sampler2D tex, vec2 uv) {
    ivec2 xy = ivec2(floor(uv * vec2(textureSize(tex,0))));
    if (!rfTagged(rfPixel(tex,xy))) return false;
    return rfTagged(rfPixel(tex,xy+ivec2(1,0))) || rfTagged(rfPixel(tex,xy+ivec2(-1,0))) ||
           rfTagged(rfPixel(tex,xy+ivec2(0,1))) || rfTagged(rfPixel(tex,xy+ivec2(0,-1)));
}
vec4 rfRigColor(sampler2D tex, vec2 uv, vec3 viewPos, int perspective) {
    vec4 color = texture(tex,uv);
    if (rfSelfRig(tex,uv)) {
        if (perspective != 0 && dot(viewPos,viewPos) < RF_NEAR_CUTOFF*RF_NEAR_CUTOFF) discard;
        color.a = 1.0;
    }
    return color;
}
