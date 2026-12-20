# 排查报告内置字体

使用 [Google Fonts 的 Noto Serif SC](https://fonts.googleapis.com/css2?family=Noto+Serif+SC:wght@400;700) v36 静态 TrueType 字体，版本 2.003，授权见 [SIL OFL 1.1](NotoSerifSC-OFL.txt)。来源文件如下。

| 字重 | 原始文件 SHA-256 |
| --- | --- |
| [Regular 400](https://fonts.gstatic.com/s/notoserifsc/v36/H4cyBXePl9DZ0Xe7gG9cyOj7uK2-n-D2rd4FY7SCqyWv.ttf) | `a513b97fa1503422d78ee1f40415db736926e2d0d8d99701bdcede8cf6f6058e` |
| [Bold 700](https://fonts.gstatic.com/s/notoserifsc/v36/H4cyBXePl9DZ0Xe7gG9cyOj7uK2-n-D2rd4FY7RlrCWv.ttf) | `478964fe127eb4503248b057f675bbb26c67b2adf6a78643ff52549d28e0a3e9` |

PDFBox 2.0.24 对共用字形的多个码点只会回写一个 Unicode 值，导致日期中的短横线、部分汉字复制后变为兼容字符。随项目分发的两份字体使用 FontTools 4.69.1 为每个重复映射复制原字形及横纵度量，保留全部 30,928 个字符映射。生成过程如下，输入为上表原文件，输出另存。

```python
from copy import deepcopy
from fontTools.ttLib import TTFont

font = TTFont(source_path, recalcTimestamp=False)
seen = set()
for code, glyph in sorted(font.getBestCmap().items()):
    if glyph not in seen:
        seen.add(glyph)
        continue
    name = f"alias{code:05X}"
    font["glyf"][name] = deepcopy(font["glyf"][glyph])
    for metrics in ("hmtx", "vmtx"):
        font[metrics][name] = font[metrics][glyph]
    for table in font["cmap"].tables:
        if code in table.cmap:
            table.cmap[code] = name
font.save(output_path)
```

通过 `platform.pdf-font-path` 和 `platform.pdf-font-bold-path` 可分别覆盖两个字重。外部文件需为静态 TrueType 轮廓。替换时应复核中文、日期及空值在 PDF 中的显示和文本提取。
