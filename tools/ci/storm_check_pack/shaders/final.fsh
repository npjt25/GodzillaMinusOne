#version 130
//The game as it comes, and in its bottom left corner what the mod tells a shader pack of King Ghidorah's storm (client.ShaderStorm), as colours:
//only for the automatic checks.
uniform sampler2D colortex0;
uniform float ghidorahStormActive, ghidorahStormIntensity, ghidorahStormOpacity, ghidorahStormRadius, ghidorahLightningIntensity, ghidorahStormFog;
uniform vec3 ghidorahStormCenter;
in vec2 texCoord;
void main() {
	vec3 color = texture2D(colortex0, texCoord).rgb;
	if (gl_FragCoord.y < 16.0 && gl_FragCoord.x < 48.0) {
		color = gl_FragCoord.x < 16.0 ? vec3(ghidorahStormActive, ghidorahStormIntensity, ghidorahStormOpacity)
				: gl_FragCoord.x < 32.0 ? vec3(ghidorahStormRadius / 1000.0, ghidorahStormFog / 3.0, ghidorahLightningIntensity)
				: vec3(length(ghidorahStormCenter.xz) / 1000.0, ghidorahStormCenter.y / 1000.0, 0.0);
	}
	gl_FragColor = vec4(color, 1.0);
}
