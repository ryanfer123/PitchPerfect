"""Repackage the bundled Apache 2.0 Vosk model for the browser worker."""
from pathlib import Path
import hashlib, zipfile, tarfile
root=Path(__file__).resolve().parents[1]
source=root/'android/app/src/main/assets/english.zip'
assert hashlib.sha256(source.read_bytes()).hexdigest()=='20663dcac4d5cb783a579c54d98339344a688e4ec6e1b4a4b059fd1235454cc7'
with zipfile.ZipFile(source) as src, tarfile.open(root/'public/english-in.tar.gz','w:gz',compresslevel=5) as out:
    for item in src.infolist():

        info=tarfile.TarInfo('model/'+item.filename.split('/',1)[1])
        if item.is_dir():
            info.type=tarfile.DIRTYPE
            info.mode=0o755
            out.addfile(info)
            continue
        info.size=item.file_size
        with src.open(item) as file:
            out.addfile(info,file)
