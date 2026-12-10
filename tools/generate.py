#!/usr/bin/env python3
"""Erzeugt für jede Minecraft-Version ein Gradle-Unterprojekt aus der Vorlage.
Aufruf: python3 tools/generate.py   (danach: gradlew build)"""
import json, os, shutil

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEMPLATE = open(os.path.join(ROOT, 'tools', 'Template.java.txt'), encoding='utf-8').read()
MOD_VERSION = '1.1.0'

# Bausteine je Minecraft-Generation (Mojang-Namen)
BASE = {
    'IMPORTS': ['net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper',
                'net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback',
                'net.minecraft.resources.ResourceLocation'],
    'CATEGORY': '    private static final String CAT = "category.nowplaying";',
    'ID': 'ResourceLocation',
    'NEW_ID': 'new ResourceLocation',
    'HUD_REGISTER': '        HudRenderCallback.EVENT.register((g, delta) -> render(g));',
    'KEY_HELPER': 'KeyBindingHelper',
    'CAT_ARG': 'CAT',
    'DEBUG_SHOWN': 'mc.options.renderDebug',
    'BENEFICIAL': 'e.getEffect().isBeneficial()',
    'NEW_TEXTURE': 'new DynamicTexture(img)',
    'FILTER': '                    tex.setFilter(true, false);',
    'BLIT': 'g.blit(ids[slot], x, y, size, size, 0, 0, src, src, src, src)',
    'GG': 'GuiGraphics',
    'TEXT': 'drawString',
    'KEY_REGISTER': 'registerKeyBinding',
    # Vergrößern (bis 1.21.5 PoseStack, ab 1.21.6 Matrix3x2fStack)
    'PUSH': 'g.pose().pushPose();\n            g.pose().scale(s, s, 1f);',
    'POP': 'g.pose().popPose();',
    'SCISSOR_POSE': 'false',
    # Eingaben im Einstellungs-Bildschirm (ab 1.21.9 KeyEvent / MouseButtonEvent)
    'AFTER_RENDER': 'afterRender',
    'SET_SCREEN': 'setScreen',
    'KEYSYM': 'InputConstants.Type.KEYSYM',
    'KEY_LAMBDA': '(s, key, scancode, mods) -> hud.settings.key(key)',
    'MOUSE_LAMBDA': '(s, mx, my, button) -> hud.settings.click(mx, my, button)',
}
NEW_POSE = {'PUSH': 'g.pose().pushMatrix();\n            g.pose().scale(s, s);', 'POP': 'g.pose().popMatrix();', 'SCISSOR_POSE': 'true'}
NEW_INPUT = {'KEY_LAMBDA': '(s, ev) -> hud.settings.key(ev.key())',
             'MOUSE_LAMBDA': '(s, ev) -> hud.settings.click(ev.x(), ev.y(), ev.button())'}

def variant(**changes):
    v = {k: (list(x) if isinstance(x, list) else x) for k, x in BASE.items()}
    for k, x in changes.items():
        if k == 'ADD_IMPORTS': v['IMPORTS'] += x
        elif k == 'DEL_IMPORTS': v['IMPORTS'] = [i for i in v['IMPORTS'] if i not in x]
        else: v[k] = x
    return v

V1_20_1 = variant()
V1_20_4 = variant(DEBUG_SHOWN='mc.getDebugOverlay().showDebugScreen()')
V1_20_6 = variant(DEBUG_SHOWN='mc.getDebugOverlay().showDebugScreen()', BENEFICIAL='e.getEffect().value().isBeneficial()')
V1_21_1 = variant(DEBUG_SHOWN='mc.getDebugOverlay().showDebugScreen()', BENEFICIAL='e.getEffect().value().isBeneficial()',
                  NEW_ID='ResourceLocation.fromNamespaceAndPath')
V1_21_4 = variant(DEBUG_SHOWN='mc.getDebugOverlay().showDebugScreen()', BENEFICIAL='e.getEffect().value().isBeneficial()',
                  NEW_ID='ResourceLocation.fromNamespaceAndPath', ADD_IMPORTS=['net.minecraft.client.renderer.RenderType'],
                  BLIT='g.blit(RenderType::guiTextured, ids[slot], x, y, 0, 0, size, size, src, src, src, src)')
V1_21_5 = variant(DEBUG_SHOWN='mc.getDebugOverlay().showDebugScreen()', BENEFICIAL='e.getEffect().value().isBeneficial()',
                  NEW_ID='ResourceLocation.fromNamespaceAndPath', ADD_IMPORTS=['net.minecraft.client.renderer.RenderType'],
                  BLIT='g.blit(RenderType::guiTextured, ids[slot], x, y, 0, 0, size, size, src, src, src, src)',
                  NEW_TEXTURE='new DynamicTexture(() -> "nowplaying_cover", img)')
V1_21_8 = variant(**NEW_POSE, DEBUG_SHOWN='mc.getDebugOverlay().showDebugScreen()', BENEFICIAL='e.getEffect().value().isBeneficial()',
                  NEW_ID='ResourceLocation.fromNamespaceAndPath',
                  DEL_IMPORTS=['net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback'],
                  ADD_IMPORTS=['net.minecraft.client.renderer.RenderPipelines',
                               'net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry'],
                  HUD_REGISTER='        HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath("nowplaying", "hud"), (g, delta) -> render(g));',
                  BLIT='g.blit(RenderPipelines.GUI_TEXTURED, ids[slot], x, y, 0, 0, size, size, src, src, src, src)',
                  NEW_TEXTURE='new DynamicTexture(() -> "nowplaying_cover", img)')
V1_21_10 = variant(**{**{k: v for k, v in V1_21_8.items() if k != 'IMPORTS'},
                      'IMPORTS': V1_21_8['IMPORTS'],
                      **NEW_INPUT,
                      'CATEGORY': '    private static final KeyMapping.Category CAT = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("nowplaying", "main"));'})
def rename_identifier(v):
    v = {k: (list(x) if isinstance(x, list) else x) for k, x in v.items()}
    v['IMPORTS'] = [i.replace('net.minecraft.resources.ResourceLocation', 'net.minecraft.resources.Identifier') for i in v['IMPORTS']]
    for k in ('ID', 'NEW_ID', 'HUD_REGISTER', 'CATEGORY'):
        v[k] = v[k].replace('ResourceLocation', 'Identifier')
    return v
V1_21_11 = rename_identifier(V1_21_10)
V1_21_11['FILTER'] = ''
V26 = rename_identifier(V1_21_10)
V26['FILTER'] = ''
V26['GG'] = 'GuiGraphicsExtractor'
V26['TEXT'] = 'text'
V26['KEY_HELPER'] = 'KeyMappingHelper'
V26['KEY_REGISTER'] = 'registerKeyMapping'
V26['AFTER_RENDER'] = 'afterExtract'
V26['SET_SCREEN'] = 'setScreenAndShow'
V26['KEYSYM'] = 'InputConstants.Type.valueOf("KEYSYM")'
V26['IMPORTS'] = [i.replace('net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper', 'net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper') for i in V26['IMPORTS']]

# Minecraft-Version → (Bausteine, unterstützter Bereich, Java, Fabric-API, remap?)
VERSIONS = [
    ('1.20.1',  V1_20_1,  '>=1.20 <=1.20.1',    17, '0.92.12+1.20.1', True),
    ('1.20.4',  V1_20_4,  '>=1.20.2 <=1.20.4',  17, '0.97.3+1.20.4', True),
    ('1.20.6',  V1_20_6,  '>=1.20.5 <=1.20.6',  21, '0.100.8+1.20.6', True),
    ('1.21.1',  V1_21_1,  '>=1.21 <=1.21.1',    21, '0.116.17+1.21.1', True),
    ('1.21.4',  V1_21_4,  '>=1.21.2 <=1.21.4',  21, '0.119.4+1.21.4', True),
    ('1.21.5',  V1_21_5,  '1.21.5',             21, '0.128.2+1.21.5', True),
    ('1.21.8',  V1_21_8,  '>=1.21.6 <=1.21.8',  21, '0.136.1+1.21.8', True),
    ('1.21.10', V1_21_10, '>=1.21.9 <=1.21.10', 21, '0.138.4+1.21.10', True),
    ('1.21.11', V1_21_11, '1.21.11',            21, '0.141.6+1.21.11', True),
    ('26.1.2',  V26,      '~26.1',              25, '0.155.3+26.1.2', False),
    ('26.2',    V26,      '~26.2',              25, '0.161.0+26.2', False),
    ('26.3',    V26,      '~26.3',              25, '0.165.0+26.3', False),
]

def main(only=None):
    vdir = os.path.join(ROOT, 'versions')
    names = []
    for mc, tok, rng, java, fapi, remap in VERSIONS:
        if only and mc not in only: continue
        names.append(mc)
        d = os.path.join(vdir, mc)
        src = os.path.join(d, 'src', 'main', 'java', 'nowplaying', 'fabric')
        res = os.path.join(d, 'src', 'main', 'resources')
        shutil.rmtree(os.path.join(d, 'src'), ignore_errors=True)
        os.makedirs(src); os.makedirs(res)
        java_src = TEMPLATE
        for k, val in tok.items():
            if k == 'IMPORTS':
                val = '\n'.join(f'import {i};' for i in sorted(val))
            java_src = java_src.replace(f'@@{k}@@', val)
        java_src = java_src.replace('@@RANGE@@', rng)
        assert '@@' not in java_src, java_src[java_src.index('@@') - 40: java_src.index('@@') + 40]
        open(os.path.join(src, 'NowPlayingMod.java'), 'w', encoding='utf-8').write(java_src)
        fmj = {
            'schemaVersion': 1, 'id': 'nowplaying', 'version': MOD_VERSION,
            'name': 'Now Playing (Spotify)',
            'description': 'Spotify im Spiel: Song, Lyrics, Warteschlange und Künstler-Effekte – verbunden mit der Now-Playing-Desktop-App. Einstellungen mit K.',
            'authors': ['Tim', 'Claude'], 'license': 'MIT', 'icon': 'assets/nowplaying/icon.png',
            'environment': 'client',
            'entrypoints': {'client': ['nowplaying.fabric.NowPlayingMod']},
            'depends': {'fabricloader': '>=0.15.0', 'minecraft': rng, 'java': f'>={java}', 'fabric-api': '*'},
        }
        open(os.path.join(res, 'fabric.mod.json'), 'w', encoding='utf-8').write(json.dumps(fmj, indent=2, ensure_ascii=False))
        props = f'minecraft_version={mc}\nfabric_api_version={fapi}\njava_release={java}\n'
        open(os.path.join(d, 'gradle.properties'), 'w').write(props)
        plugin = 'net.fabricmc.fabric-loom-remap' if remap else 'net.fabricmc.fabric-loom'
        deps = (f'''    minecraft "com.mojang:minecraft:${{project.minecraft_version}}"
    mappings loom.officialMojangMappings()
    modImplementation "net.fabricmc:fabric-loader:${{rootProject.loader_version}}"
    modImplementation "net.fabricmc.fabric-api:fabric-api:${{project.fabric_api_version}}"''' if remap else
                f'''    minecraft "com.mojang:minecraft:${{project.minecraft_version}}"
    implementation "net.fabricmc:fabric-loader:${{rootProject.loader_version}}"
    implementation "net.fabricmc.fabric-api:fabric-api:${{project.fabric_api_version}}"''')
        out_task = 'remapJar' if remap else 'jar'
        build = f'''plugins {{
    id '{plugin}'
}}

base {{ archivesName = "nowplaying-fabric-{mc}" }}
version = "{MOD_VERSION}"

dependencies {{
{deps}
}}

sourceSets.main.java.srcDir rootProject.file('common/src/main/java')
sourceSets.main.resources.srcDir rootProject.file('shared-resources')

tasks.withType(JavaCompile).configureEach {{
    it.options.release = project.java_release as int
    it.options.encoding = 'UTF-8'
}}

java {{
    sourceCompatibility = JavaVersion.toVersion(project.java_release)
    targetCompatibility = JavaVersion.toVersion(project.java_release)
}}

tasks.register('collect', Copy) {{
    from {out_task}
    into rootProject.file('dist')
}}
build.finalizedBy collect
'''
        open(os.path.join(d, 'build.gradle'), 'w').write(build)
    settings = '''pluginManagement {
    repositories {
        maven { name = 'Fabric'; url = 'https://maven.fabricmc.net/' }
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id 'net.fabricmc.fabric-loom-remap' version "${loom_version}"
        id 'net.fabricmc.fabric-loom' version "${loom_version}"
    }
}
rootProject.name = 'nowplaying-mod'
''' + '\n'.join(f"include 'versions:{n}'" for n in names) + '\n'
    open(os.path.join(ROOT, 'settings.gradle'), 'w').write(settings)
    print('Versionen:', ', '.join(names))

if __name__ == '__main__':
    import sys
    main(sys.argv[1:] or None)
