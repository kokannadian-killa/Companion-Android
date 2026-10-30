# Superseded: the launcher icon layers, Play hi-res icon and feature graphic are now built (repo-relative,
# from design/raw/base-open-raw.jpg) by make_store_assets.py. Kept as a shim so old instructions still work.
import os, runpy, sys
runpy.run_path(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'make_store_assets.py'), run_name='__main__')
