# Makes app/src/main/assets/archivo.ttf from the design font: only the letters, weights and widths the app uses.
# Needs fonttools and brotli: python3 tools/font.py design/prototype/archivo.woff2 app/src/main/assets/archivo.ttf
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools import subset
src,out=sys.argv[1:3]
f=TTFont(src); f.flavor=None
f=instantiateVariableFont(f,{'wght':(500,600,700),'wdth':(62,100,100)})
o=subset.Options(); o.layout_features=['kern','mark','tnum','ccmp','locl','rvrn']; o.hinting=False
s=subset.Subsetter(o); s.populate(unicodes=[*range(0x20,0x7f),*range(0xa0,0x180),0x2013,0x2014,0x2018,0x2019,0x201c,0x201d,0x2026,0x2212]); s.subset(f)
f.save(out)
