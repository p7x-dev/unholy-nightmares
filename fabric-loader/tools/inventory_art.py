"""Batch the 64px inventory palette variants through the build JDK."""
import os
from pathlib import Path
import subprocess

ARMOR = {'helmet','chestplate','leggings','boots'}
_jobs = []


def art(path, kind, color):
    if path.stem == 'nightmare_greatsword':
        kind = 'nightmare_greatsword'
    if path.stem == 'astral_crystal':
        kind = 'star'
    _jobs.append(f'{kind}\t{color}\t{path}\n')


def render_icons():
    java = str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    subprocess.run([java, '-Djava.awt.headless=true', 'tools/InventoryArt.java'],
                   input=''.join(_jobs), encoding='utf-8', check=True)
    _jobs.clear()
