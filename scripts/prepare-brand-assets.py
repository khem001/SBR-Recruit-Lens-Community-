#!/usr/bin/env python3
"""Community build: no external provider artwork is redistributed or fetched."""
import pathlib, sys
out=pathlib.Path(sys.argv[1])/'brands'
out.mkdir(parents=True,exist_ok=True)
(out/'sources.tsv').write_text('',encoding='utf-8')
