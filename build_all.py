from pathlib import Path
import os
import subprocess
import sys

root = Path(__file__).resolve().parent
wrapper = [str(root / 'gradlew.bat')] if os.name == 'nt' else ['sh', './gradlew']
for project in [root, root / 'v26', *sorted((root / 'ports').iterdir())]:
    if not (project / 'build.gradle').is_file():
        continue
    subprocess.run([*wrapper, '-p', str(project), 'build'], cwd=root, check=True)
subprocess.run([sys.executable, 'package_release.py'], cwd=root, check=True)
