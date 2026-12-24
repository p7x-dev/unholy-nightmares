"""Reproducible pack builder. Input is a locally built Unholy Nightmares jar."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile
import zipfile
import forest

here = Path(__file__).resolve().parent

# Only these fields are needed to tint the texture pack's ore blocks. Keep the
# release builder independent from the mod's registry-generation tooling.
ORES = [
    ('silver','c8eaff','overworld'), ('titanium','99a2cb','overworld'),
    ('cobalt','377fff','overworld'), ('adamantite','ed4766','overworld'),
    ('deep_crystal','4ffcd0','overworld'), ('infernium','ff8432','nether'),
    ('hellstone','b43446','nether'), ('ember_crystal','ffda59','nether'),
    ('moonstone_crystal','bda6ff','overworld'), ('sunstone_crystal','ffbf73','nether'),
    ('enderium','9843da','end'), ('astral_crystal','5ee4ff','end'),
    ('void','9550fa','veil'), ('abyssal','1981ad','veil'),
    ('oblivion_crystal','ebe0fe','veil'), ('nightmare','cf214f','veil'),
    ('tidal_crystal','38d9cb','overworld'), ('dawnsteel','ffa676','overworld'),
]

java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
resolution=int(sys.argv[2]) if len(sys.argv)>2 else 128
if resolution not in (128,256,512,1024,2048):
    raise SystemExit('resolution must be 128, 256, 512, 1024, or 2048')
def generate(source,*args):
    subprocess.run([java,'-Djava.awt.headless=true',here/source,*args],check=True)

with tempfile.TemporaryDirectory() as work:
    root=Path(work)
    mod=root/'mod'
    base=root/'base.zip'
    result=root/f'Unholy-Nightmares-{resolution}x.zip'
    generate('BuildPack.java',sys.argv[1],base,str(resolution))
    rock={'overworld':'54505d','nether':'672e32','end':'d4d69f','veil':'322b47'}
    generate('TerrainArt.java',root/'blocks',mod,*[f'{name}:{color}:{rock[realm]}' for name,color,realm in ORES],
             'shadow:864baf:46414b','ember:ff9240:692d28','end:9166eb:d4d69f')
    assets=here.parent/'fabric-loader/src/main/resources/assets/lycanitesreborn/textures'
    # Only hand-authored single-image masters enter the pack. Contact-sheet crops
    # are concept art and stay out until each icon has its own detailed source.
    authored={str(path.relative_to(assets)).replace('_hd.png','.png'):path
              for path in assets.rglob('*_hd.png') if path.name=='black_book_hd.png'}
    with zipfile.ZipFile(base) as src,zipfile.ZipFile(result,'w',zipfile.ZIP_DEFLATED,compresslevel=2) as out:
        for path in src.namelist():
            if path.startswith('assets/lycanitesreborn/textures/'):
                rel=path.removeprefix('assets/lycanitesreborn/textures/')
                if rel in authored: continue
            replacement=mod/Path(path).name
            if '/textures/block/' in path and replacement.is_file():
                out.write(replacement,path)
            else:
                out.writestr(path,src.read(path))
        for rel,path in authored.items():
            out.write(path,'assets/lycanitesreborn/textures/'+rel)
    with zipfile.ZipFile(result) as archive:
        assert archive.testzip() is None
        assert len(set(archive.namelist()))==len(archive.namelist())
        print(len(archive.namelist()),'pack entries')
    (here/result.name).write_bytes(result.read_bytes())
