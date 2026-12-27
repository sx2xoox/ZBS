"""총 35정. 숫자는 확정 시안(A안) 시트의 점 좌표다. 총구가 오른쪽이고 아래로 갈수록 y가 커진다.

부품 이름: bolt는 노리쇠·펌프·공이, mag는 탄창, sight는 조준하면 화면의 조준기에 자리를 내주는 부품.
"""
from gun_shapes import Gun


# ── 01 권총 P-9

def pistol(y):
    """몸통, 방아쇠, 탄창은 세 정이 같다. y는 기본 권총 줄과의 차이."""
    g = Gun(0.045, 740, 3.0, 292 + y)
    with g.at(0, y):
        g.outline("charcoal", 20, "630,271 639,271 639,267 900,267 900,292 746,292 740,298 730,337 727,338 722,365 718,366"
                  " 713,392 713,402 634,402 634,366 640,366 645,339 650,338 654,317 658,317 658,293 650,290 649,284 630,284")
        g.bar("jet", 22, 649, 402, 718, 415, "mag", 0)
        g.outline("grey", 13, "676,300 712,300 700,402 655,402", "mag", 0)
        g.outline("charcoal", 8, "797,290 806,290 806,336 748,336 741,331 733,331 736,318 749,327 797,327")
        g.outline("grey", 4, "751,290 764,290 764,308 770,318 767,322 761,320 753,310")
        g.flat("jet", 20.6, 829, 277, 900, 281)
        g.teeth("jet", 16, 849, 900, 288, 295, 17, 8)
        g.outline("grey", 22.6, "712,312 730,317 727,329 709,324", band=0)
        g.flat("jet", 20.8, 776, 273, 782, 284)
        g.outline("grey", 6, "633,233 645,233 650,238 643,251 633,244")
        g.grips((676, 330), (690, 372), 24, "cup")
    return g


def grip_panel(g, y, material):
    with g.at(0, y):
        g.outline(material, 21.5, "680,284 725,284 705,365 696,393 648,393 648,367 653,366 658,341 663,340 666,319 671,318"
                  " 671,293 680,292", band=5 if material == "white" else 0,
                  grow=0.5 if material == "white" else 0)


def serrations(g, x, y0, y1, count, step=11, half=22.6):
    for i in range(count):
        a, b = x + i * step, y1 - y0
        lean = b * 0.27
        g.outline("hole", half, f"{a + lean},{y0} {a + lean + 5},{y0} {a + 5},{y1} {a},{y1}", "bolt", 0)


def short_slide(g, y):
    with g.at(0, y):
        g.outline("jet", 22, "652,226 900,226 900,266 640,266", "bolt")
        g.bar("grey", 23.2, 750, 229, 794, 249, "bolt", 0)
        g.flat("hole", 22.5, 723, 238, 748, 247, "bolt")
        serrations(g, 657, 234, 266, 5)
        g.outline("charcoal", 10, "663,217 672,217 674,226 677,229 662,229", "sight", 0)
        g.outline("charcoal", 5, "880,218 895,218 896,227 878,227", "sight", 0)
        g.bar("grey", 11, 896, 234, 909, 259)


def p9_standard():
    g = pistol(0)
    short_slide(g, 0)
    grip_panel(g, 0, "white")
    g.outline("yellow", 23, "707,256 877,256 877,266.5 705,266.5", "bolt", 0)
    g.bore(909, 246, 5)
    return g.aim((909, 246), 667, 226)


def p9_silent():
    g = pistol(247)
    short_slide(g, 247)
    grip_panel(g, 247, "jet")
    g.flat("red", 20.8, 756, 525, 764, 533)
    g.bar("jet", 23, 914, 470, 1081, 517, cut=10)
    g.flat("hole", 23.4, 954, 480, 956, 507)
    g.bore(1081, 493, 7)
    return g.aim((1081, 493), 667, 473)


def p9_revolver():
    g = Gun(0.045, 740, 3.0, 820)
    g.outline("charcoal", 17, "715,718 730,718 730,712 849,712 849,785 842,795 842,819 808,819 801,826 721,826 721,812"
              " 701,812 701,806 690,804 683,795 668,775 667,767 690,762 710,750 710,735 716,728")
    g.flat("hole", 17.6, 739, 723, 820, 801)
    g.bar("grey", 25, 742, 726, 813, 799, "mag", 13)
    g.bar("yellow", 25.6, 748, 725.4, 756, 799.6, "mag", 13.2)
    for y0, y1 in ((755, 768), (740, 743), (782, 785)):
        g.flat("hole", 25.5, 767, y0, 812, y1, "mag")
    g.outline("jet", 16, "849,716 1008,716 1008,768 1001,776 1001,781 849,781", band=10)
    g.slots(15.2, 721, 727, (867, 894), (916, 942), (963, 990))
    g.flat("grey", 16.6, 849, 760, 907, 770)
    g.bar("grey", 9, 1006, 729, 1015, 757)
    g.bore(1015, 743, 5)
    g.outline("charcoal", 9, "715,707 721,702 725,702 725,707 755,707 757,713 730,713 730,720 715,720", "sight", 0)
    g.outline("charcoal", 5, "970,710 985,710 985,703 1003,703 1004,717 964,717", "sight", 0)
    g.outline("grey", 6, "671,730 688,730 692,737 700,737 704,728 713,728 713,740 708,752 694,762 682,765 682,757"
              " 692,755 692,745 683,740 671,738", "bolt", 0)
    g.flat("grey", 18, 702, 770, 720, 783)
    g.outline("jet", 19, "658,775 683,775 683,795 690,804 701,806 701,812 721,812 721,845 701,845 698,868 692,869 692,890"
              " 686,891 686,914 632,914 632,906 624,906 624,858 632,857 632,838 638,837 638,823 645,822 645,813 652,812"
              " 652,803 658,802")
    g.outline("charcoal", 7, "721,820 731,820 731,846 738,852 786,852 792,846 792,819 801,819 801,853 793,854 793,861"
              " 736,861 736,854 721,849")
    g.outline("grey", 4, "740,818 763,818 759,830 760,838 765,842 764,847 757,846 750,836 748,824", band=0)
    g.grips((672, 838), (684, 868), 24, "cup")
    g.pivot(704, 762)
    return g.aim((1015, 743), 722, 712)


def p9_burst():
    g = pistol(745)
    g.outline("jet", 22, "661,968 963,968 963,1003 918,1003 905,1011 648,1011 655,980", "bolt")
    g.outline("charcoal", 20, "905,1011 918,1003 963,1003 963,1015 955,1029 905,1029")
    g.outline("white", 23, "661,968 762,968 762,992 905,992 905,1011 648,1011 655,980", "bolt", 6, grow=0.5)
    g.bar("white", 22.8, 763, 972, 814, 992, "bolt", 0)
    g.flat("hole", 23.6, 736, 983, 762, 991, "bolt")
    g.outline("charcoal", 23.4, "675,977 725,977 715,1011 666,1011", "bolt", 0)
    serrations(g, 671, 977, 1011, 4, 12, 23.8)
    grip_panel(g, 745, "jet")
    g.outline("charcoal", 10, "672,957 683,957 683,964 695,964 695,970 672,970", "sight", 0)
    g.outline("charcoal", 5, "943,957 958,957 958,970 934,970 936,964 943,964", "sight", 0)
    g.bar("grey", 11, 960, 976, 973, 1001)
    g.bar("jet", 22, 972, 967, 1042, 1009)
    g.slots(22.6, 975, 997, (985, 995), (1004, 1014), (1022, 1032))
    g.bore(1042, 988, 7)
    return g.aim((1042, 988), 678, 968)


def p9_rapid():
    g = Gun(0.045, 752, 3.0, 1280)
    g.outline("jet", 21, "640,1220 854,1220 854,1280 651,1280 651,1273 640,1273", band=8)
    g.bar("charcoal", 12, 629, 1230, 641, 1266)
    g.flat("hole", 21.6, 711, 1230, 755, 1248)
    g.flat("grey", 22, 722, 1232, 755, 1246, "bolt")
    g.bar("grey", 7, 801, 1208, 819, 1222, "bolt", 0)
    g.flat("hole", 21.6, 757, 1237, 816, 1244)
    g.flat("grey", 21.8, 836, 1261, 847, 1271)
    g.outline("charcoal", 21.7, "664,1222 854,1222 854,1250 778,1250 776,1255 696,1255", band=0)
    g.flat("hole", 22, 711, 1230, 755, 1248)
    g.flat("hole", 22, 757, 1237, 816, 1244)
    g.bar("charcoal", 20, 854, 1216, 1004, 1272, cut=10)
    for y0, y1, spans in ((1224, 1229, ((872, 892), (904, 924), (936, 956), (968, 988))),
                          (1241, 1249, ((874, 904), (915, 944), (955, 985))),
                          (1260, 1265, ((872, 892), (904, 924), (936, 956), (968, 988)))):
        g.slots(20.6 if y0 == 1241 else 16, y0, y1, *spans)
    g.bar("grey", 8, 1002, 1235, 1017, 1254)
    g.bar("jet", 13, 1016, 1231, 1047, 1257)
    g.flat("hole", 13.6, 1025, 1240, 1038, 1248)
    g.bore(1047, 1244, 5)
    g.outline("charcoal", 9, "645,1204 661,1204 661,1211 669,1211 669,1221 645,1221", "sight", 0)
    g.outline("charcoal", 5, "986,1203 1002,1203 1002,1217 978,1217 978,1210 986,1210", "sight", 0)
    g.outline("charcoal", 7, "839,1206 853,1206 853,1221 832,1221 832,1213 839,1213", "sight", 0)
    g.outline("charcoal", 18, "685,1280 752,1280 752,1367 757,1368 757,1377 685,1377 685,1331 691,1330 691,1314 696,1313"
              " 696,1291 691,1290 685,1285")
    g.flat("jet", 18.6, 710, 1296, 738, 1355)
    g.flat("red", 19, 703, 1357, 752.6, 1368)
    g.bar("grey", 13, 702, 1330, 746, 1444, "mag", 0)
    g.flat("jet", 13.6, 712, 1386, 718, 1430, "mag")
    g.bar("charcoal", 16, 703, 1443, 753, 1454, "mag", 0)
    g.outline("charcoal", 7, "803,1280 811,1280 811,1319 760,1319 752,1311 752,1303 763,1311 803,1311")
    g.outline("grey", 4, "763,1280 773,1280 773,1294 778,1303 773,1306 764,1297", band=0)
    g.grips((716, 1318), (892, 1273), 20, "cup")
    return g.aim((1047, 1244), 652, 1220)


# ── 02 기관단총 M-9

def smg(y, front=990, port=18.6):
    """리시버, 손잡이, 방아쇠, 가늠자. 다섯 정이 같다."""
    g = Gun(0.06, 775, 9.0, 316 + y)
    g.shift = 0, y
    g.outline("jet", 17, f"700,250 708,242 730,236 {front},236 {front},286 706,286 700,280", band=8)
    g.bar("charcoal", 10, 745, 233, front, 238, cut=0)
    g.teeth("charcoal", 11, 772, 880, 231, 235, 12, 6)
    g.teeth("charcoal", 11, front - 36, front - 8, 231, 235, 12, 6)
    g.flat("hole", port, 815, 254, 858, 274)
    g.flat("grey", port + 0.3, 818, 257, 857, 271, "bolt")
    g.flat("hole", port + 0.5, 836, 261, 857, 265, "bolt")
    g.outline("charcoal", 14, "701,285 880,285 880,297 870,303 870,324 823,335 823,316 738,316 734,306 724,303 701,303")
    g.outline("jet", 13, "738,312 770,312 770,342 747,388 752,400 748,403 713,384 738,330")
    g.outline("grey", 15.5, "823,333 870,322 875,336 826,341", band=0)
    g.outline("grey", 3.5, "786,314 792,314 793,332 796,338 790,338 786,330", band=0)
    g.flat("grey", 14.8, 752, 297, 768, 303)
    g.flat("hole", 14.6, 806, 296, 820, 309)
    g.flat("grey", 14.9, 810, 299, 817, 306)
    g.flat("grey", 14.8, 870, 288, 877, 296)
    g.outline("charcoal", 9, "735,226 742,219 750,219 750,211 757,211 759,226 770,227 770,237 735,237", "sight", 0)
    g.outline("charcoal", 6, f"{front - 15},208 {front - 5},208 {front},216 {front},238 {front - 16},238", "sight", 0)
    g.grips((741, 344), (935, 303), 16, "cup")
    return g


def smg_guard(g, material="charcoal"):
    g.outline(material, 6.5, "770,314 776,314 776,336 784,342 806,342 812,334 818,334 818,338 808,348 781,348 770,338")


def smg_panel(g, points, half=18):
    g.outline("white", half, points, band=7, grow=0.5)


def smg_forend(g, front=990, holes=False):
    if holes:
        g.bar("charcoal", 16, 860, 254, front, 298, cut=7)
        spans = ((900, 918), (926, 943), (951, 968))
        g.slots(12.5, 257, 260, *spans)
        g.slots(16.6, 269, 276, *spans)
        g.slots(12.5, 290, 293, *spans)
    else:
        g.bar("charcoal", 16, 882, 254, front, 302, cut=7)
        g.slots(16.8, 263, 281, *((902 + i * 11, 908 + i * 11) for i in range(7)), material="jet")
        g.flat("grey", 16.8, front - 13, 267, front - 5, 275)
        g.flat("jet", 14, 900, 291, front - 2, 303)
    g.teeth("charcoal", 9, 903, front - 14, 301, 306, 12, 6)
    g.outline("charcoal", 7, f"{front - 10},300 {front},300 {front},318 {front - 7},316", band=0)


def smg_handle(g, material, x=941):
    g.flat("hole", 17.8, x - 58, 248, x + 4, 252)
    g.bar(material, 20.5, x, 244, x + 19, 252, "bolt", 0)


def smg_magazine(g, bottom, stripe=None):
    """앞으로 살짝 기운 네모 탄창. bottom은 뒤쪽 아랫변의 높이."""
    def along(x, y):
        return f"{x + (y - 336) * 0.165:.1f},{y - (x - 831) * 0.155:.1f}"
    g.outline("grey", 10, " ".join((along(831, 330), along(869, 330), along(869, bottom), along(831, bottom))), "mag")
    for x in (840, 862):
        g.outline("jet", 10.6, " ".join((along(x, 344), along(x + 4, 344), along(x + 4, bottom - 10), along(x, bottom - 10))),
                  "mag", 0)
    if stripe:
        g.outline("red", 11, " ".join((along(830.5, stripe), along(869.5, stripe), along(869.5, stripe + 14),
                                       along(830.5, stripe + 14))), "mag", 0)
    g.outline("charcoal", 12.5, " ".join((along(828, bottom), along(872, bottom), along(872, bottom + 10),
                                          along(828, bottom + 10))), "mag", 0)


def smg_barrel(g, *pieces):
    for material, half, x0, y0, x1, y1 in pieces:
        g.bar(material, half, x0, y0, x1, y1)


def folding_stock(g, back):
    """접이식 개머리판. back은 뒤 끝의 x."""
    g.bar("charcoal", 8, back + 30, 262, 735, 281)
    g.outline("charcoal", 10, f"{back},255 {back + 34},255 {back + 36},286 {back + 23},289 {back + 23},349 {back + 1},349")
    g.outline("charcoal", 7, f"{back + 30},284 {back + 41},286 {back + 28},338 {back + 21},338", band=0)
    g.bar("jet", 15, 692, 253, 702, 303, cut=0)
    g.flat("grey", 17.6, 705, 251, 712, 274)


def m9_standard():
    g = smg(0, port=19)
    smg_panel(g, "724,248 882,248 882,286 724,286")
    g.flat("yellow", 18.8, 723, 247.6, 883, 256)
    smg_forend(g)
    g.flat("yellow", 17.6, 883, 252, 942, 256)
    smg_handle(g, "yellow")
    smg_guard(g)
    smg_magazine(g, 431)
    smg_barrel(g, ("charcoal", 6, 988, 246, 999, 260), ("charcoal", 8, 988, 265, 1037, 283), ("grey", 10, 1002, 263, 1012, 288))
    folding_stock(g, 600)
    g.bore(1037, 274, 4.5)
    return g.aim((1037, 274), 745, 233)


def m9_rapid():
    g = smg(265, 978)
    smg_forend(g, 978, True)
    smg_handle(g, "charcoal", 926)
    g.flat("jet", 17.6, 755, 268, 811, 275)
    smg_guard(g)
    smg_magazine(g, 447, 417)
    g.bar("charcoal", 12, 696, 255, 703, 297, cut=0)
    g.bar("grey", 10, 692, 268, 697, 282, cut=0)
    smg_barrel(g, ("charcoal", 6, 976, 246, 987, 258), ("grey", 8, 976, 268, 996, 281), ("charcoal", 11, 988, 261, 996, 290),
               ("charcoal", 16, 995, 255, 1049, 292))
    g.slots(16.6, 261, 283, (1019, 1027), (1033, 1041))
    g.bore(1049, 273, 6)
    g.grips((741, 344), (930, 299), 16, "cup")
    return g.aim((1049, 273), 745, 233)


def m9_silent():
    g = smg(539, port=19)
    smg_panel(g, "724,242 978,242 978,258 882,258 882,287 724,287")
    smg_forend(g)
    smg_handle(g, "yellow", 945)
    smg_guard(g, "yellow")
    g.flat("yellow", 15.4, 813, 297, 820, 308)
    g.flat("yellow", 15.4, 871, 290, 879, 298)
    smg_magazine(g, 431)
    folding_stock(g, 572)
    smg_barrel(g, ("yellow", 6, 990, 244, 1004, 258), ("charcoal", 9, 988, 264, 1014, 291), ("charcoal", 18, 1013, 257, 1147, 294))
    g.flat("jet", 18.5, 1040, 266, 1044, 285)
    g.bore(1147, 275, 5)
    return g.aim((1147, 275), 745, 233)


def m9_drum():
    g = smg(803)
    smg_panel(g, "725,242 980,242 980,258 725,258", 17.6)
    smg_forend(g)
    smg_handle(g, "charcoal", 945)
    smg_guard(g)
    drum = "820,328 872,319 886,323 893,335 905,411 893,419 845,435 833,413 822,357"
    g.outline("charcoal", 22, drum, "mag", 0)
    g.outline("jet", 27, "826,340 868,332 882,337 893,405 850,424 837,405", "mag", 10)
    g.outline("yellow", 28, "822,374 884,361 888,378 826,392", "mag", 0)
    g.outline("jet", 13, "560,261 666,261 701,247 710,247 710,303 674,303 578,343 557,343 557,264", band=9)
    g.flat("grey", 13.6, 567, 266, 573, 338)
    g.bar("charcoal", 15, 700, 255, 716, 303, cut=0)
    smg_barrel(g, ("charcoal", 6, 988, 245, 1004, 258), ("grey", 9, 988, 265, 1131, 285))
    g.flat("jet", 9.4, 1110, 270, 1112, 280)
    g.bore(1131, 275, 4.5)
    return g.aim((1131, 275), 745, 233)


def m9_assault():
    g = smg(1059, 1013, 19.4)
    g.bar("charcoal", 16, 882, 254, 1013, 302, cut=7)
    smg_panel(g, "723,244 902,244 902,261 882,261 882,290 723,290")
    g.outline("red", 19, "722,260 815,260 815,279 824,281 824,291 722,291", band=0)
    g.slots(17.6, 252, 257, (912, 928), (935, 950), (958, 973), (980, 995))
    g.slots(16.8, 268, 286, *((910 + i * 12, 917 + i * 12) for i in range(7)), material="jet")
    g.teeth("charcoal", 9, 906, 1000, 301, 306, 12, 6)
    g.outline("charcoal", 7, "1003,300 1013,300 1013,314 1006,314", band=0)
    g.flat("grey", 20.5, 723, 251, 732, 261, "bolt")
    smg_guard(g)
    smg_magazine(g, 398)
    g.outline("charcoal", 13, "571,259 578,256 664,256 706,243 722,243 722,300 592,300 592,355 578,355 571,351", band=9)
    g.outline("charcoal", 11, "592,317 620,317 628,305 640,300 664,300 664,303 626,319 610,349 592,349", band=0)
    g.flat("jet", 13.6, 570, 262, 579, 353)
    g.bar("jet", 15, 706, 253, 716, 302, cut=0)
    g.bar("charcoal", 12, 935, 299, 973, 313, cut=0)
    g.outline("jet", 11, "942,312 968,312 970,373 966,377 944,377 940,371")
    g.slots(11.6, 330, 333, (941, 970), material="charcoal")
    g.slots(11.6, 342, 345, (941, 970), material="charcoal")
    g.slots(11.6, 354, 357, (941, 970), material="charcoal")
    smg_barrel(g, ("charcoal", 6, 1011, 245, 1023, 258), ("grey", 8, 1011, 266, 1032, 284), ("charcoal", 13, 1031, 261, 1074, 288))
    g.slots(13.6, 266, 270, (1050, 1068))
    g.slots(13.6, 277, 282, (1050, 1068))
    g.bore(1074, 274, 5)
    g.grips((741, 344), (955, 342), 11, "fist")
    return g.aim((1074, 274), 745, 233)


# ── 03 소총 R-5

def rifle(y):
    g = Gun(0.066, 745, 14.7, 320 + y)
    g.shift = 0, y
    g.outline("jet", 17, "700,243 862,243 862,294 700,294", band=8)
    g.bar("charcoal", 13, 674, 256, 702, 306, cut=0)
    g.flat("grey", 14.5, 686, 268, 700, 280)
    g.bar("charcoal", 11, 690, 244, 714, 254, "bolt", 0)
    g.outline("charcoal", 14, "700,293 862,293 850,306 850,328 790,345 790,320 704,320 700,306")
    g.outline("jet", 13, "705,320 737,320 737,350 733,351 733,364 727,365 727,378 720,380 719,404 713,405 676,391 676,380"
              " 684,378 684,365 690,363 690,351 697,350 697,338 701,336")
    g.outline("charcoal", 6.5, "738,318 745,318 745,338 751,345 783,345 788,338 792,338 792,350 738,350")
    g.outline("grey", 3.5, "753,318 760,318 760,334 764,341 758,341 754,333", band=0)
    g.outline("grey", 15.5, "788,344 850,329 852,336 790,352", band=0)
    g.flat("grey", 14.8, 725, 302, 735, 311)
    g.flat("hole", 14.6, 778, 300, 793, 316)
    g.flat("grey", 14.9, 782, 303, 789, 312)
    g.grips((710, 350), (925, 303), 17, "cup")
    return g


def rifle_details(g, panel=False):
    """배출구와 노리쇠 전진기."""
    g.outline("white" if panel else "charcoal", 18.6, "702,268 745,272 745,276 704,284", band=0)
    g.outline("white" if panel else "grey", 20, "760,257 774,260 777,272 760,276", band=0)
    g.flat("hole", 19 if panel else 17.8, 778, 266, 846, 283)
    g.flat("charcoal" if panel else "grey", 19.4 if panel else 18.3, 781, 269, 843, 280, "bolt")


def rifle_rail(g, x0, x1, skip=0):
    g.bar("charcoal", 9, x0, 241, x1, 246, cut=0)
    g.teeth("charcoal", 10, x0 + skip, x1, 238, 242, 12.2, 6.5)


def rifle_sight(g):
    g.outline("charcoal", 9, "718,226 723,226 723,210 730,210 730,227 738,234 745,234 745,244 718,244", "sight", 0)


def curved_magazine(g, band=False):
    g.outline("grey", 10, "793,340 848,330 850,365 860,402 860,412 805,426 803,420 795,385", "mag")
    for x in (810, 831):
        g.outline("jet", 10.6, f"{x},347 {x + 3},346 {x + 5},380 {x + 14},413 {x + 10},414 {x + 2},382", "mag", 0)
    if band:
        g.outline("yellow", 11.2, "800,404 856,392 859,404 803,418", "mag", 0)
    g.outline("charcoal", 12.5, "803,417 860,403 861,412 805,426", "mag", 0)


def sliding_stock(g, back):
    """길이를 줄이는 개머리판."""
    g.bar("grey", 9, 650, 264, 676, 290)
    g.outline("charcoal", 13, f"{back},260 {back + 3},258 652,258 652,306 640,308 631,324 612,324 578,343 565,345 541,365"
              f" {back + 7},365 {back + 1},292", band=13)
    g.flat("jet", 13.6, back + 13, 270, back + 15, 352)
    g.flat("hole", 13.4, 550, 308, 575, 312)
    g.flat("hole", 13.4, 546, 318, 551, 341)
    g.flat("jet", 13.4, back + 22, 283, 640, 291)


def rifle_barrel(g, block, tube, brake, y=277):
    g.bar("charcoal", 11, *block)
    g.bar("grey", 7, tube[0], y - 8, tube[1], y + 8)
    g.bar("jet", 12, *brake)


def r5_standard():
    g = rifle(0)
    rifle_rail(g, 743, 1003, 4)
    g.flat("yellow", 17.8, 700, 259, 862, 266)
    rifle_details(g)
    g.outline("white", 17, "862,248 1003,248 1003,293 887,293 887,306 862,306", band=9)
    g.slots(16.4, 253, 258, (907, 930), (938, 960), (976, 999))
    g.bar("charcoal", 18, 934, 265, 1003, 286, cut=0)
    g.slots(18.6, 266, 285, *((940 + i * 11, 944 + i * 11) for i in range(6)), material="jet")
    g.bar("jet", 12, 887, 292, 1003, 302, cut=0)
    g.teeth("jet", 12, 889, 1003, 301, 307, 12, 6.5)
    rifle_barrel(g, (1002, 264, 1035, 287), (1033, 1090), (1100, 265, 1135, 290))
    g.bar("charcoal", 10, 1087, 265, 1096, 290)
    g.flat("hole", 12.6, 1107, 271, 1129, 277)
    g.bar("charcoal", 7, 1006, 250, 1040, 264, cut=0)
    g.outline("charcoal", 6, "1004,250 1019,215 1022,210 1033,210 1034,254 1028,254 1028,226 1022,232 1013,250", "sight", 0)
    g.outline("charcoal", 5, "1024,286 1039,286 1039,294 1030,299 1024,296", band=0)
    rifle_sight(g)
    curved_magazine(g)
    sliding_stock(g, 518)
    g.bore(1135, 277, 5)
    return g.aim((1135, 277), 726, 242)


def scope(g, back, front, y, tube, bell=None, tall=17, ring=None, box_at=None, cap="charcoal", trim=None):
    """사각 조준경. tube는 가운데 관 (x0, x1), bell은 넓어지기 시작하는 x와 다 넓어진 x."""
    end = back + 57
    g.bar("charcoal", tall, back, y - tall, end, y + tall, "sight", 6)
    g.flat("jet", tall + 0.5, back + 8, y - tall + 6, back + 10, y + tall - 6, "sight")
    g.bar("jet", tall - 3, end, y - tall + 3, end + 7, y + tall - 3, "sight", 5)
    g.bar("charcoal", 11, end, y - 11, tube, y + 11, "sight", 4)
    if bell:
        a, b = bell
        wide = tall + 4.5
        for i in range(3):                                       # 앞으로 갈수록 한 단씩 넓어진다
            size = 11 + (wide - 11) * (i + 1) / 4
            g.bar("charcoal", size, a + (b - a) * i / 3, y - size, b, y + size, "sight", size * 0.36)
        g.bar("charcoal", wide, b, y - wide, front, y + wide, "sight", 7)
        if ring:
            g.bar("yellow", wide + 0.7, ring[0], y - wide - 0.7, ring[1], y + wide + 0.7, "sight", 7.2)
        g.flat("hole", wide - 6, front - 1, y - wide + 6, front + 0.6, y + wide - 6, "sight")
    else:
        g.flat("hole", 7, front - 1, y - 7, front + 0.6, y + 7, "sight")
    g.flat("hole", tall - 6, back - 0.6, y - tall + 6, back + 1, y + tall - 6, "sight")
    x = box_at
    g.bar("charcoal", 15, x - 14, y - 14, x + 14, y + 14, "sight", 4)
    g.flat("grey", 15.8, x - 9, y - 9, x + 9, y + 9, "sight")
    g.bar(cap, 9, x - 10, y - tall - 11, x + 10, y - tall - 4, "sight", 0)
    if trim:
        g.bar(trim, 9.4, x - 9, y - tall - 5, x + 9, y - tall + 1, "sight", 0)
    g.bar("jet", 8, x - 8, y - tall - 5, x + 8, y - 12, "sight", 0)


def scope_mount(g, y, base, *rings):
    """조준경을 총에 묶는 고리와 받침."""
    for x in rings:
        g.bar("jet", 13.5, x, y - 14, x + 14, y + 16, "sight", 4)
        g.bar("jet", 7, x + 1, y + 12, x + 13, base, "sight", 0)


def r5_precise():
    g = rifle(288)
    g.outline("white", 18, "702,243 722,243 722,250 862,250 862,292 711,292 702,280", band=8, grow=0.5)
    rifle_details(g, True)
    rifle_rail(g, 725, 1054, 4)
    g.bar("jet", 19, 862, 249, 888, 305, cut=8)
    g.bar("charcoal", 18, 888, 249, 1055, 305, cut=8)
    for y0, y1, half in ((257, 261, 14.5), (272, 278, 18.6), (288, 292, 18.6)):
        g.slots(half, y0, y1, (914, 938), (949, 974), (985, 1010), (1020, 1045))
    g.bar("charcoal", 6, 1053, 254, 1080, 265, cut=0)
    rifle_barrel(g, (1053, 266, 1079, 287), (1077, 1152), (1151, 266, 1190, 289))
    g.bar("charcoal", 10, 1137, 265, 1149, 289)
    g.flat("hole", 12.6, 1160, 272, 1182, 279)
    g.outline("charcoal", 6, "1038,227 1046,212 1052,212 1052,247 1030,247 1030,240 1038,237", "sight", 0)
    g.outline("jet", 13, "513,261 637,261 637,312 533,350 513,350", band=9)
    g.flat("grey", 13.6, 525, 268, 527, 344)
    g.outline("charcoal", 9, "637,266 674,266 674,300 656,302 637,310", band=5)
    g.bar("jet", 11, 752, 236, 830, 246, "sight", 0)
    g.bar("jet", 11, 760, 226, 841, 238, "sight", 0)
    scope(g, 688, 924, 210.5, 853, (850, 880), 18, (904, 914), 801)
    scope_mount(g, 210.5, 228, 759, 828)
    curved_magazine(g)
    g.bore(1190, 277.5, 5)
    return g.aim((1190, 277.5), 690, 242)


def r5_short():
    g = rifle(538)
    rifle_rail(g, 743, 995, 4)
    rifle_details(g)
    g.bar("jet", 17.5, 862, 256, 888, 304, cut=7)
    g.bar("charcoal", 17, 888, 252, 995, 304, cut=8)
    g.outline("red", 18, "915,251 948,251 954,262 954,288 957,292 957,304.5 915,304.5", band=0)
    g.slots(18.6, 260, 264, (898, 921), (929, 953), (963, 988))
    g.bar("charcoal", 19, 934, 269, 995, 289, cut=0)
    g.slots(19.6, 270, 288, *((940 + i * 11, 944 + i * 11) for i in range(5)), material="jet")
    g.bar("charcoal", 5, 994, 256, 1005, 266, cut=0)
    g.bar("grey", 7, 994, 271, 1011, 287)
    g.bar("jet", 12, 1010, 267, 1044, 290)
    g.flat("hole", 12.6, 1020, 274, 1038, 280)
    g.outline("charcoal", 6, "973,213 986,213 987,247 966,247 966,239 973,235", "sight", 0)
    rifle_sight(g)
    curved_magazine(g)
    sliding_stock(g, 530)
    g.bore(1044, 278.5, 5)
    g.grips((710, 350), (905, 305), 17, "cup")
    return g.aim((1044, 278.5), 726, 242)


def r5_burst():
    g = rifle(792)
    g.outline("white", 18, "700,243 718,243 718,251 862,251 862,294 711,294 700,283", band=8, grow=0.5)
    rifle_details(g, True)
    rifle_rail(g, 743, 980, 4)
    g.bar("jet", 19, 862, 255, 888, 305, cut=8)
    g.bar("charcoal", 18, 888, 248, 1005, 305, cut=8)
    for y0, y1, half in ((261, 266, 18.6), (277, 283, 18.6), (292, 295, 18.6)):
        g.slots(half, y0, y1, (899, 924), (935, 960), (971, 996))
    g.bar("charcoal", 6, 1028, 256, 1037, 266, cut=0)
    rifle_barrel(g, (1004, 254, 1030, 291), (1028, 1090), (1088, 264, 1145, 293), 277.5)
    g.slots(12.6, 271, 287, (1102, 1109), (1116, 1123), (1130, 1137))
    g.outline("charcoal", 6, "980,238 988,226 989,212 1000,212 1002,249 980,249", "sight", 0)
    rifle_sight(g)
    curved_magazine(g, True)
    sliding_stock(g, 519)
    g.bore(1145, 278, 5)
    return g.aim((1145, 278), 726, 242)


def r5_heavy():
    g = Gun(0.066, 745, 14.7, 1373)
    g.outline("jet", 18, "684,1296 862,1296 862,1346 690,1346 680,1335", band=6)
    g.outline("white", 19, "697,1298 862,1298 862,1344 694,1344 686,1336 686,1306", band=7, grow=0.5)
    g.bar("charcoal", 11, 678, 1297, 700, 1307, "bolt", 0)
    g.flat("hole", 20, 771, 1313, 845, 1331)
    g.flat("grey", 20.3, 773, 1316, 836, 1329, "bolt")
    g.outline("charcoal", 21, "752,1320 771,1320 771,1331 764,1333 752,1329", "bolt", 0)
    g.outline("charcoal", 15, "672,1344 862,1344 850,1355 850,1378 775,1398 773,1374 690,1374 690,1360 672,1360")
    with g.at(-15, 1051):
        g.outline("jet", 13, "705,320 737,320 737,350 733,351 733,364 727,365 727,378 720,380 719,404 713,405 676,391 676,380"
                  " 684,378 684,365 690,363 690,351 697,350 697,338 701,336")
    g.outline("charcoal", 6.5, "722,1372 728,1372 728,1391 735,1396 765,1396 770,1389 775,1389 775,1402 722,1402")
    g.outline("grey", 3.5, "739,1372 745,1372 745,1383 748,1390 743,1390 740,1382", band=0)
    g.flat("grey", 15.6, 706, 1355, 727, 1361)
    g.flat("hole", 15.6, 763, 1353, 780, 1369)
    g.outline("grey", 16.5, "775,1391 850,1376 852,1384 777,1400", band=0)
    g.outline("grey", 12, "778,1390 848,1380 848,1448 779,1460", "mag")
    for x in (787, 805, 827):
        g.flat("jet", 12.6, x, 1400, x + 4, 1442, "mag")
    g.outline("charcoal", 14, "777,1450 849,1438 849,1448 777,1461", "mag", 0)
    g.outline("charcoal", 14, "513,1310 520,1308 660,1308 673,1305 690,1305 690,1362 617,1361 604,1373 604,1393 600,1401"
              " 515,1401", band=10)
    g.outline("jet", 17, "548,1310 553,1303 646,1303 646,1320 634,1338 553,1338 548,1332")
    g.flat("jet", 14.6, 513, 1318, 529, 1398)
    g.flat("hole", 14.5, 546, 1353, 561, 1360)
    g.bar("jet", 15.5, 658, 1306, 672, 1361, cut=0)
    g.bar("charcoal", 10, 700, 1290, 1024, 1297, cut=0)
    g.teeth("charcoal", 11, 740, 1024, 1286, 1291, 12.6, 7)
    g.bar("charcoal", 20, 862, 1296, 1024, 1352, cut=8)
    g.bar("jet", 13, 888, 1350, 1022, 1358, cut=0)
    g.bar("red", 20.6, 965, 1295, 991, 1352.6, cut=8.2)
    g.flat("red", 11.6, 965, 1285.6, 991, 1297)
    g.slots(21, 1308, 1313, (905, 933), (944, 972), (984, 1011))
    g.bar("jet", 12, 1023, 1312, 1127, 1337)
    g.flat("grey", 12.6, 1031, 1320, 1112, 1328)
    g.outline("charcoal", 20, "1125,1303 1180,1303 1187,1311 1187,1346 1130,1346 1125,1340", band=9)
    g.slots(20.6, 1318, 1339, (1138, 1155), (1161, 1178))
    g.bore(1187, 1326, 8)
    g.outline("charcoal", 9, "703,1279 706,1262 718,1262 720,1275 730,1280 738,1280 738,1296 703,1296", "sight", 0)
    g.outline("charcoal", 7, "1002,1281 1004,1260 1017,1260 1018,1297 1000,1297", "sight", 0)
    g.grips((695, 1401), (930, 1358), 19, "cup")
    return g.aim((1187, 1326), 712, 1290)


# ── 04 샷건 S-12

def shotgun(y):
    return Gun(0.0605, 730, 15.4, 350 + y)


def shotgun_stock(g, material="jet", back=472):
    """뺨 닿는 곳이 꺾이고 아래가 비스듬한 통짜 개머리판."""
    g.outline(material, 13, f"{back},314 {back + 18},312 625,309 640,322 654,322 656,316 678,310 680,301 696,298 708,349"
              f" 690,350 680,357 672,362 664,373 662,398 652,398 617,389 619,380 {back + 28},421 {back + 4},421", band=11)


def shotgun_guard(g, right=800):
    g.outline("charcoal", 6.5, f"712,347 721,347 721,368 730,374 757,374 765,367 765,347 {right},347 {right},354 788,357"
              " 783,363 775,364 773,375 766,382 722,382 720,374 712,372" if right > 790 else
              "712,347 721,347 721,368 730,374 763,374 771,367 771,347 781,347 781,366 773,375 772,382 722,382 720,374"
              " 712,372")
    g.outline("grey", 3.5, "729,346 738,346 738,360 744,369 738,371 729,360", band=0)


def bead(g, x, y):
    """산탄총 앞 가늠쇠. (x, y)는 받침의 왼쪽 아래."""
    with g.at(x - 1186, y - 283):
        g.outline("charcoal", 5, "1200,266 1217,266 1217,276 1220,284 1186,284 1190,276 1200,275", "sight", 0)


def s12_pump():
    g = shotgun(0)
    shotgun_stock(g)
    g.flat("charcoal", 13.6, 473, 320, 491, 415)
    g.outline("charcoal", 16, "696,298 733,280 887,280 887,353 862,353 860,349 708,349", band=10)
    g.bar("jet", 8, 775, 271, 885, 282, cut=0)
    g.flat("hole", 16.6, 795, 289, 864, 312)
    g.flat("grey", 16.9, 801, 295, 862, 311)
    g.slots(16.6, 325, 332, (720, 727), (770, 777), material="grey")
    g.outline("charcoal", 9, "736,278 737,267 744,259 756,259 758,267 773,267 773,281 736,281", "sight", 0)
    shotgun_guard(g)
    g.bar("charcoal", 11, 885, 284, 1232, 312)
    g.bar("jet", 9, 885, 312, 967, 322, cut=0)
    g.bar("charcoal", 10, 885, 321, 1222, 347)
    g.bar("jet", 12, 1186, 311, 1205, 351, cut=0)
    g.bar("jet", 15, 976, 303, 1110, 361, "bolt", 7)
    for x in (967, 1109):
        g.bar("yellow", 15.6, x, 302.6, x + 10, 361.4, "bolt", 7)
    g.bar("charcoal", 13, 1004, 301, 1100, 312, "bolt", 0)
    bead(g, 1186, 283)
    g.bore(1232, 298, 7)
    g.bore(1222, 334, 4)
    g.grips((684, 342), (1043, 361), 15, "cup")
    return g.aim((1232, 298), 747, 280)


def s12_double():
    g = shotgun(242)
    g.outline("white", 13, "534,558 627,558 640,571 654,571 656,563 674,558 682,548 702,541 757,521 757,591 706,591 690,598"
              " 683,604 679,612 673,617 673,630 667,632 667,653 655,653 620,643 622,633 545,659 540,658", band=11)
    g.outline("jet", 14.6, "517,560 534,558 540,659 522,659", band=0)
    g.outline("red", 13.8, "534,557.5 547,557.5 551,657 541,659", band=0)
    g.outline("red", 13.8, "691,546 702,542.5 704,570 712,571 716,591 706,591.4 701,573 691,573", band=0)
    g.outline("charcoal", 17, "757,521 775,512 790,512 790,552 884,552 884,591 757,591 757,573 767,573 767,540 757,540", band=8)
    g.flat("grey", 17.6, 850, 565, 862, 577)
    g.outline("charcoal", 6, "716,517 730,513 738,520 757,514 757,524 735,532 716,532", band=0)
    g.bar("charcoal", 14, 780, 512, 1163, 550, "bolt", 9)
    g.bar("jet", 5, 776, 505, 1170, 513, "bolt", 0)
    g.bar("charcoal", 13, 1040, 551, 1163, 586, "bolt", 8)
    g.bar("jet", 15.5, 884, 550, 1051, 597, "bolt", 6)
    g.flat("hole", 15.9, 1036, 556, 1038, 592, "bolt")
    for y0, y1 in ((511, 550), (550, 587)):
        g.bar("jet", 15.5, 1162, y0, 1187, y1, "bolt", 7)
        g.flat("hole", 8, 1186, (y0 + y1) / 2 - 8, 1187.6, (y0 + y1) / 2 + 8, "bolt")
        g.flat("hole", 16, 1168, (y0 + y1) / 2 - 10, 1180, (y0 + y1) / 2 + 10, "bolt")
    g.flat("grey", 5, 1151, 497, 1172, 506, "bolt")
    with g.at(0, 242):
        shotgun_guard(g, 781)
    g.pivot(868, 584)
    g.grips((683, 584), (968, 597), 16, "cup")
    return g.aim((1187, 531), 770, 507)


def slanted_magazine(g, x, y, length, curve=0):
    """옆에 홈 두 줄이 있는 큰 네모 탄창."""
    side = f"{x},{y} {x + 68},{y} {x + 69},{y + 40} {x + 78 + curve},{y + length - 14} {x + 8 + curve},{y + length} {x + 2},{y + 42}"
    g.outline("grey", 11, side, "mag")
    for a in (13, 45):
        g.outline("jet", 11.6, f"{x + a},{y + 8} {x + a + 5},{y + 8} {x + a + 5},{y + 34} {x + a + 11 + curve},{y + length - 20}"
                  f" {x + a + 6 + curve},{y + length - 19} {x + a},{y + 36}", "mag", 0)
    g.outline("charcoal", 13.5, f"{x + 4 + curve},{y + length - 3} {x + 80 + curve},{y + length - 18} {x + 82 + curve},{y + length - 7}"
              f" {x + 7 + curve},{y + length + 8}", "mag", 0)


def s12_slug():
    g = shotgun(496)
    with g.at(5, 496):
        shotgun_stock(g, "charcoal", 477)
        g.flat("jet", 13.6, 478, 320, 494, 414)
        shotgun_guard(g)
    g.outline("charcoal", 16, "700,794 735,778 894,778 894,845 712,845", band=9)
    g.outline("white", 17, "735,778 894,778 894,844 793,844 793,822 746,822 735,810", band=8, grow=0.5)
    g.bar("jet", 8, 738, 768, 894, 780, cut=0)
    g.flat("hole", 17.8, 758, 797, 807, 803)
    g.flat("grey", 18.2, 807, 785, 873, 808)
    g.bar("jet", 14, 893, 779, 1199, 840, cut=9)
    g.bar("grey", 10, 1197, 787, 1224, 824)
    g.bar("yellow", 10.6, 1214, 786.4, 1222, 824.6, cut=4.4)
    g.bar("charcoal", 17, 948, 807, 1089, 850, "bolt", 6)
    g.bar("grey", 8, 893, 817, 950, 840, "bolt", 0)
    bead(g, 1158, 778)
    slanted_magazine(g, 809, 843, 78)
    scope(g, 755, 913, 736.5, 853, (853, 868), 18, None, 817)
    g.bar("jet", 9, 783, 758, 851, 771, "sight", 0)
    g.bar("jet", 7, 790, 745, 800, 760, "sight", 0)
    g.bar("jet", 7, 831, 745, 842, 760, "sight", 0)
    g.bore(1224, 805, 6)
    g.grips((690, 838), (1018, 850), 17, "cup")
    return g.aim((1224, 805), 757, 777)


def s12_auto():
    g = shotgun(729)
    with g.at(-3, 729):
        shotgun_stock(g, "charcoal", 488)
        g.flat("jet", 13.6, 489, 320, 505, 412)
        shotgun_guard(g)
    g.outline("white", 17, "692,1026 724,1012 898,1012 898,1079 704,1079", band=8, grow=0.5)
    g.outline("yellow", 17.8, "690,1026 701,1021 717,1079.5 703,1079.5", band=0)
    g.outline("yellow", 17.8, "802,1072 814,1056 898.4,1056 898.4,1079.5 802,1079.5", band=0)
    g.bar("jet", 8, 768, 1003, 898, 1014, cut=0)
    g.flat("hole", 17.8, 752, 1031, 804, 1038)
    g.flat("hole", 17.8, 804, 1019, 878, 1043)
    g.flat("grey", 18.2, 807, 1021, 876, 1041, "bolt")
    g.bar("charcoal", 21, 855, 1032, 868, 1047, "bolt", 0)
    g.slots(18.3, 1057, 1063, (720, 727), (777, 784), material="charcoal")
    g.outline("charcoal", 9, "725,1005 733,988 748,988 753,997 770,997 770,1012 725,1012", "sight", 0)
    g.bar("charcoal", 11, 897, 1014, 1221, 1040)
    g.bar("charcoal", 16, 952, 1008, 1081, 1037, cut=5)
    g.slots(16.6, 1017, 1025, (966, 990), (1004, 1029), (1042, 1066))
    g.outline("jet", 16, "898,1036 1081,1036 1081,1087 1063,1087 1058,1081 944,1081 940,1087 898,1087", band=9)
    g.slots(16.6, 1055, 1079, *((946 + i * 20, 954 + i * 20) for i in range(6)), material="charcoal")
    g.bar("charcoal", 10, 1080, 1050, 1191, 1073)
    g.bar("jet", 12, 1146, 1040, 1166, 1077, cut=0)
    bead(g, 1163, 1012)
    slanted_magazine(g, 809, 1077, 107, 1)
    g.bore(1221, 1027, 6)
    g.grips((681, 1071), (1005, 1084), 16, "cup")
    return g.aim((1221, 1027), 740, 1012)


def s12_wide():
    g = shotgun(977)
    g.outline("jet", 17, "690,1275 727,1254 846,1254 846,1332 830,1332 826,1326 701,1326 697,1308 690,1290", band=11)
    g.outline("yellow", 17.8, "757,1254 778,1254 774,1268 774,1315 777,1326 757,1326 753,1315 753,1265", band=10, grow=0.4)
    g.bar("charcoal", 8, 736, 1245, 860, 1256, cut=0)
    g.flat("hole", 17.6, 782, 1263, 831, 1284)
    g.flat("grey", 17.9, 788, 1268, 829, 1283)
    g.flat("hole", 17.6, 828, 1304, 835, 1311)
    g.outline("charcoal", 6, "685,1262 697,1257 701,1261 720,1257 720,1262 693,1274", band=0)
    g.bar("charcoal", 13, 845, 1254, 1043, 1302)
    for i, size in enumerate((25.5, 28.5, 31.5)):                 # 네모나게 벌어지는 총구
        g.bar("charcoal", 14 + i * 4, 1041 + i * 12, 1278 - size - 1, 1080, 1278 + size + 1, cut=5)
    g.bar("jet", 27, 1078, 1244, 1109, 1312, cut=9)
    g.flat("hole", 20, 1108, 1254, 1109.6, 1302)
    g.flat("hole", 27.5, 1086, 1256, 1102, 1300)
    g.bar("jet", 16, 892, 1293, 1000, 1336, "bolt", 6)
    g.bar("grey", 9, 845, 1302, 1022, 1326)
    g.bar("jet", 11, 1020, 1302, 1032, 1326)
    g.outline("jet", 14, "650,1293 662,1284 690,1275 697,1308 700,1345 672,1395 678,1402 672,1412 660,1411 615,1387 642,1336"
              " 652,1333 657,1317 650,1303", band=8)
    with g.at(-10, 977):
        shotgun_guard(g)
    g.outline("charcoal", 6, "1010,1245 1022,1235 1037,1235 1038,1256 998,1256 1003,1247", "sight", 0)
    g.grips((664, 1345), (946, 1336), 16, "cup")
    return g.aim((1109, 1278), 700, 1254)


# ── 05 저격총 D-7

def sniper(y):
    return Gun(0.06, 730, 15.2, 418 + y)


def sniper_guard(g):
    g.outline("charcoal", 6, "686,414 693,414 693,433 702,438 722,438 728,430 728,414 738,414 738,432 728,444 698,444 687,434")
    g.outline("grey", 3.5, "701,414 706,414 707,430 712,434 704,434 701,427", band=0)
    g.outline("charcoal", 4, "737,424 745,424 741,442 735,442", band=0)


def bolt_handle(g, x, y):
    """오른쪽으로 꺾인 노리쇠 손잡이. (x, y)는 기본 저격총과의 차이."""
    with g.at(x, y):
        g.pivot(705, 375)
        g.bar("grey", 8, 687, 370, 722, 381, "bolt", 0)
        g.bar("charcoal", 9.5, 702, 368, 710, 383, "bolt", 0)
        g.outline("grey", 3, "709,374 718,374 718,392 712,396 709,392", "bolt", 0, side=14)
        g.outline("charcoal", 5, "711,392 717,397 713,408 702,404 700,398", "bolt", 0, side=18)


def straight_magazine(g, x, y0, y1, wide=58):
    g.outline("grey", 10, f"{x},{y0} {x + wide},{y0} {x + wide},{y1 - 9} {x},{y1}", "mag")
    for a in (8, wide - 21):
        g.flat("jet", 10.6, x + a, y0 + 12, x + a + 4, y1 - 18, "mag")
    g.outline("charcoal", 12, f"{x - 1},{y1 - 8} {x + wide + 1},{y1 - 18} {x + wide + 1},{y1 - 9} {x - 1},{y1 + 1}", "mag", 0)


def d7_standard(y=0, scope_trim=True):
    g = sniper(y)
    g.shift = 0, y
    g.outline("charcoal", 14, "466,390 470,387 617,387 631,403 645,403 660,396 664,389 675,387 690,379 747,379 747,416 668,417"
              " 668,428 660,434 657,448 651,466 614,452 608,449 500,477 472,478 468,470", band=9)
    g.flat("jet", 14.6, 467, 396, 484, 470)
    g.flat("hole", 14.5, 503, 433, 515, 444)
    g.outline("white", 16, "509,383 513,380 594,380 599,386 595,410 586,417 512,417 508,413", band=7)
    g.outline("charcoal", 15, "739,379 935,379 935,416 834,416 800,421 742,425 739,416", band=9)
    g.bar("jet", 11.5, 719, 364, 833, 381)
    g.bar("grey", 12.4, 748, 371, 799, 383, cut=0)
    g.teeth("charcoal", 9, 719, 833, 359, 366, 14, 9)
    sniper_guard(g)
    bolt_handle(g, 0, 0)
    straight_magazine(g, 747, 414, 477)
    scope(g, 666, 889, 333.5, 822, (820, 851), 16.5, (873, 880) if scope_trim else None, 771, trim="yellow" if scope_trim else None)
    scope_mount(g, 333.5, 352, 733, 797)
    g.bar("jet", 10, 734, 349, 811, 362, "sight", 0)
    g.grips((656, 420), (890, 416), 15, "cup")
    if not scope_trim:
        return g
    g.bar("charcoal", 10, 831, 366, 1008, 381)
    g.teeth("charcoal", 8, 896, 1004, 360, 367, 13, 8)
    g.bar("jet", 16, 924, 378, 1014, 412, cut=6)
    g.slots(16.6, 388, 394, (930, 950), (957, 977), (984, 1004))
    g.bar("grey", 7, 1006, 372, 1142, 389)
    g.bar("charcoal", 10, 1121, 367, 1141, 391)
    g.outline("charcoal", 5, "1122,362 1131,354 1140,353 1141,369 1121,369", "sight", 0)
    g.bar("jet", 13, 1141, 368, 1197, 394)
    g.flat("hole", 13.6, 1164, 374, 1190, 382)
    g.bore(1197, 381, 5)
    return g.aim((1197, 381), 668, 364)


def d7_silent():
    g = d7_standard(894, False)
    g.bar("charcoal", 9, 831, 364, 1074, 381)
    g.bar("charcoal", 15, 930, 382, 1009, 410, cut=6)
    g.slots(15.6, 393, 399, (952, 973), (979, 999))
    g.outline("yellow", 15.8, "678,381 945,381 945,386.5 804,386.5 804,390 742,390 742,386.5 676,386.5", band=0)
    g.bar("jet", 11, 1072, 358, 1083, 385)
    g.bar("jet", 19, 1081, 352, 1237, 391, cut=8)
    g.flat("charcoal", 20, 1109, 361, 1111, 382)
    g.bore(1237, 371.5, 5)
    return g.aim((1237, 371.5), 668, 364)


def d7_bolt():
    g = sniper(223)
    g.outline("charcoal", 14, "468,614 472,610 620,610 635,626 653,626 660,618 690,607 700,601 850,601 850,628 832,636 748,645"
              " 739,640 683,640 676,650 672,661 664,690 624,679 626,672 617,669 549,688 549,697 470,697", band=9)
    g.flat("jet", 14.6, 469, 618, 486, 690)
    g.flat("hole", 14.5, 503, 648, 517, 662)
    g.outline("white", 16, "512,607 515,603 602,603 606,607 601,625 592,634 512,634", band=6)
    g.outline("jet", 14.6, "848,601 1027,601 1027,626 1022,631 848,636", band=8)
    g.bar("jet", 11.5, 728, 588, 848, 603)
    g.bar("grey", 12.4, 757, 592, 813, 605, cut=0)
    g.teeth("charcoal", 9, 728, 848, 581, 589, 14, 9)
    bolt_handle(g, 9, 220)
    with g.at(9, 223):
        sniper_guard(g)
    g.outline("grey", 10, "754,638 814,634 814,668 755,679", "mag")
    g.flat("jet", 10.6, 765, 650, 769, 665, "mag")
    g.flat("jet", 10.6, 792, 647, 796, 661, "mag")
    g.outline("charcoal", 12, "754,672 815,661 815,668 755,680", "mag", 0)
    g.bar("grey", 8, 846, 588, 1235, 608, cut=5)
    g.outline("charcoal", 5, "1209,574 1224,574 1224,581 1228,589 1184,589 1200,581 1209,581", "sight", 0)
    scope(g, 668, 918, 550, 842, (840, 873), 17, (902, 909), 786, trim="yellow")
    scope_mount(g, 550, 583, 743, 815)
    g.bore(1235, 598, 4)
    g.grips((666, 643), (930, 634), 14, "cup")
    return g.aim((1235, 598), 670, 588)


def d7_light():
    g = sniper(437)
    g.outline("charcoal", 11, "467,816 655,816 655,842 610,842 600,835 495,835 495,900 467,900", band=8)
    g.outline("charcoal", 11, "493,884 549,873 558,840 568,838 577,846 598,846 611,836 620,842 602,856 568,856 555,884 500,900"
              " 493,900", band=5)
    g.flat("jet", 11.6, 467, 822, 481, 896)
    g.flat("grey", 11.5, 498, 838, 508, 848)
    g.outline("jet", 14, "520,808 524,805 608,805 611,812 604,822 598,825 522,825", band=0)
    g.bar("jet", 13, 638, 810, 660, 844, cut=0)
    g.outline("jet", 15, "672,793 829,793 829,845 672,845", band=0)
    g.outline("white", 16, "674,810 680,793 829,793 829,841 815,845 815,854 739,872 739,855 680,855 670,845 674,838", band=8, grow=0.4)
    g.outline("red", 16.8, "658,813 666,803 676,802 676,824 739,824 739,835 679,835 679,846 658,846", band=0)
    g.bar("jet", 9, 680, 793, 988, 798, cut=0)
    g.teeth("jet", 10, 706, 988, 789, 794, 13, 8)
    g.flat("hole", 16.7, 711, 812, 755, 819)
    g.flat("hole", 16.7, 754, 806, 810, 822)
    g.flat("grey", 17.1, 757, 808, 807, 820, "bolt")
    g.bar("grey", 19.5, 757, 811, 764, 818, "bolt", 0)
    g.flat("grey", 16.8, 687, 840, 698, 846)
    g.flat("charcoal", 16.8, 744, 839, 751, 849)
    g.flat("charcoal", 16.8, 817, 833, 824, 839)
    g.bar("red", 16.8, 829, 800, 843, 846, cut=7)
    g.bar("charcoal", 16, 843, 797, 988, 846, cut=7)
    g.slots(16.6, 805, 811, (871, 891), (900, 920), (928, 949), (957, 978))
    g.slots(16.6, 822, 828, (871, 891), (900, 920), (928, 949), (957, 978))
    g.bar("grey", 6, 986, 802, 1012, 811, cut=0)
    g.bar("charcoal", 9, 1010, 801, 1034, 835)
    g.bar("grey", 7, 986, 817, 1089, 833)
    g.bar("charcoal", 11, 1087, 815, 1146, 836)
    g.flat("hole", 11.6, 1111, 820, 1138, 828)
    g.outline("charcoal", 5, "1021,785 1033,784 1034,803 1010,803 1021,797", "sight", 0)
    g.outline("jet", 12, "670,852 700,852 700,872 696,884 690,886 690,900 683,903 681,924 643,911 645,903 653,899 655,886"
              " 662,884 664,872 670,870", band=7)
    g.outline("white", 6.5, "700,852 706,852 706,870 714,877 735,877 742,870 742,858 748,858 748,870 737,881 710,881 700,872", band=0)
    g.outline("grey", 3.5, "715,852 720,852 720,863 724,870 718,870 715,862", band=0)
    g.outline("grey", 10, "757,860 810,848 811,913 757,926", "mag")
    g.flat("jet", 10.6, 764, 872, 768, 913, "mag")
    g.flat("jet", 10.6, 790, 866, 795, 908, "mag")
    g.outline("charcoal", 12, "756,920 812,910 812,918 757,928", "mag", 0)
    scope(g, 675, 823, 765, 823, None, 15.5, None, 773)
    scope_mount(g, 765, 786, 735, 797)
    g.bar("jet", 10, 735, 785, 811, 797, "sight", 0)
    g.bore(1146, 825, 4.5)
    g.grips((674, 880), (915, 846), 16, "cup")
    return g.aim((1146, 825), 677, 793)


def d7_heavy():
    g = sniper(675)
    g.bar("white", 17, 487, 1033, 1026, 1074, cut=8)
    g.outline("jet", 15, "466,1046 476,1031 492,1031 492,1122 468,1122", band=8)
    g.outline("jet", 18, "510,1033 518,1026 631,1026 631,1036 624,1047 516,1047 510,1043", band=0)
    g.outline("charcoal", 11, "490,1073 500,1073 500,1101 566,1096 581,1073 590,1073 580,1100 578,1118 570,1122 555,1121 545,1115"
              " 490,1122", band=6)
    g.bar("charcoal", 10, 680, 1027, 1024, 1034, cut=0)
    g.teeth("charcoal", 11, 700, 1024, 1023, 1028, 13, 8)
    g.outline("jet", 8, "661,1034 663,1022 671,1015 680,1019 698,1019 698,1028 678,1034", band=0)
    g.outline("hole", 17.7, "663,1060 663,1051 711,1049 722,1041 816,1041 816,1060", band=0)
    g.outline("charcoal", 18.2, "724,1043 814,1043 814,1058 690,1058 690,1054 714,1052", "bolt", 0)
    g.bar("grey", 6, 801, 1045, 810, 1061, "bolt", 0, side=19)
    g.outline("white", 15, "721,1067 828,1067 828,1077 821,1092 722,1111", band=6)
    g.outline("charcoal", 13, "637,1073 721,1073 721,1092 652,1092 648,1084", band=5)
    g.outline("jet", 12, "652,1091 681,1091 680,1118 676,1127 668,1130 668,1145 661,1148 663,1158 658,1161 624,1152 624,1143"
              " 634,1138 634,1126 644,1122 644,1110 652,1107", band=7)
    g.outline("white", 6.5, "681,1090 687,1090 687,1105 694,1112 712,1112 716,1106 721,1106 721,1111 713,1117 690,1117 681,1108", band=0)
    g.outline("grey", 3.5, "695,1090 700,1090 700,1099 704,1106 698,1106 695,1098", band=0)
    g.outline("grey", 12, "729,1100 813,1086 813,1147 730,1162", "mag")
    for x in (738, 762, 783):
        g.flat("jet", 12.6, x, 1108, x + 5, 1146, "mag")
    g.outline("charcoal", 13.6, "729,1154 814,1139 814,1148 730,1163", "mag", 0)
    g.bar("red", 18, 840, 1032, 865, 1075, cut=8.4)
    g.bar("red", 7, 841, 1074, 863, 1086, cut=0)
    g.flat("hole", 7.5, 847, 1075, 857, 1081)
    for y0, y1 in ((1039, 1045), (1063, 1069)):
        g.slots(17.6, y0, y1, *((881 + i * 28, 897 + i * 28) for i in range(5)))
    g.bar("grey", 11, 1024, 1040, 1153, 1062)
    g.bar("charcoal", 14, 1150, 1036, 1171, 1066)
    g.outline("charcoal", 24, "1164,1037 1170,1030 1227,1030 1236,1040 1236,1062 1227,1070 1172,1070 1164,1062", band=9)
    g.slots(24.6, 1040, 1061, (1181, 1197), (1203, 1222))
    g.bore(1236, 1051, 8)
    g.bar("jet", 9, 958, 1074, 1000, 1084, cut=0)
    g.bar("charcoal", 11, 968, 1085, 991, 1105, cut=0)
    for side in (-9, 9):
        g.bar("grey", 3.5, 988, 1088, 1104, 1099, cut=0, side=side)
        g.bar("grey", 3, 998, 1077, 1098, 1083, cut=0, side=side)
        g.bar("jet", 4, 1101, 1078, 1111, 1108, cut=0, side=side)
        g.bar("charcoal", 4.4, 1077, 1086, 1090, 1101, cut=0, side=side)
    scope(g, 647, 888, 993.5, 817, (815, 845), 17, None, 762)
    scope_mount(g, 993.5, 1014, 720, 788)
    g.bar("jet", 10, 720, 1012, 803, 1028, "sight", 0)
    g.grips((656, 1118), (905, 1074), 17, "cup")
    return g.aim((1236, 1051), 650, 1027)


# ── 06 화승총

STOCK_TOP = "476,376 605,376 610,384 640,384 641,376 659,376 659,366 677,366 677,357 696,357 696,348 752,348"
STOCK_BELOW = ("662,411 662,425 640,425 640,432 627,432 627,438 609,438 609,444 591,444 591,452 573,452 573,459 555,459"
               " 555,466 537,466 537,473 518,473 518,480 478,480 468,430 468,376")


def matchlock(y):
    g = Gun(0.06, 730, 15.2, 406 + y)
    g.shift = 0, y
    return g


def matchlock_guard(g):
    g.outline("brass", 6.5, "670,406 679,406 679,432 726,432 726,406 748,406 748,417 735,417 735,434 727,434 727,442 678,442"
              " 678,435 670,435", band=0)
    g.outline("jet", 3.5, "695,405 703,405 705,420 706,426 700,429 696,420", band=0)


def butt_plate(g):
    g.bar("brass", 14, 467, 374, 477, 431, cut=0)
    g.bar("brass", 14, 476, 429, 485, 481, cut=0)


def matchlock_lock(g, plate="charcoal", pan="charcoal", out=0):
    """오른쪽의 네모난 격발 장치. 용두가 높이 솟는다. out은 굵은 총에서 밖으로 미는 거리."""
    g.outline(plate, 3, "678,375 696,375 696,366 790,366 790,374 816,374 816,392 688,392 688,384 678,384", band=0, side=out + 15)
    g.flat("hole", 3, 770, 380, 799, 384, side=out + 15.5)
    g.outline("grey", 3, "717,310 727,310 727,320 747,320 747,327 755,327 755,340 734,340 734,350 740,354 740,378 726,392"
              " 704,382 712,362 720,362 720,352 717,350", band=0, side=out + 19)
    g.outline("charcoal", 3, "715,366 725,370 722,378 712,375", band=0, side=out + 20)
    g.outline(pan if pan != "charcoal" else "grey", 3,
              "752,358 764,358 764,340 781,322 790,328 773,345 779,362 789,362 789,373 752,373", band=0, side=out + 17)
    g.flat("jet", 4, 752, 352, 789, 360, side=out + 13)


def ramrod(g, x0, x1, y):
    g.bar("grey", 3.5, x0, y - 4, x1, y + 4, "mag", 0)
    g.bar("jet", 6, x1, y - 8, x1 + 14, y + 9, "mag", 0)


def barrel_band(g, x, y0, y1, half=15, material="brass"):
    g.bar(material, half, x, y0, x + 19, y1, cut=4)


def ml_standard():
    g = matchlock(0)
    g.outline("walnut", 13, f"{STOCK_TOP} 752,366 1149,366 1149,387 995,387 995,408 843,408 843,411 {STOCK_BELOW}")
    butt_plate(g)
    matchlock_guard(g)
    matchlock_lock(g)
    g.bar("charcoal", 10.8, 740, 349, 1238, 381, cut=7)
    g.bar("yellow", 11.4, 1171, 348.4, 1191, 381.6, cut=7)
    barrel_band(g, 878, 345, 411)
    barrel_band(g, 1038, 345, 403)
    ramrod(g, 995, 1211, 393)
    g.outline("charcoal", 5, "1212,338 1226,338 1226,350 1206,350 1212,344", "sight", 0)
    g.bore(1238, 365, 6)
    g.grips((664, 398), (930, 409), 13, "cup")
    return g.aim((1238, 365), 735, 349)


def ml_twin():
    g = matchlock(234)
    g.shift = 0, 0
    g.outline("walnut", 13, "468,598 605,598 610,608 633,608 633,598 652,598 652,589 670,589 670,580 688,580 688,571 706,571"
              " 706,561 752,561 752,589 1007,589 1007,645 843,645 843,640 664,640 658,649 648,649 648,658 630,658 630,667"
              " 602,667 602,675 584,675 584,683 566,683 566,690 548,690 548,698 530,698 530,706 468,706")
    g.bar("brass", 14, 467, 597, 485, 707, cut=0)
    with g.at(0, 234):
        matchlock_guard(g)
    with g.at(0, 224):
        matchlock_lock(g)
    g.bar("charcoal", 11, 740, 562, 1148, 595, cut=7)
    g.bar("charcoal", 11, 1000, 601, 1148, 631, cut=7)
    for x, y1 in ((878, 647), (969, 647), (1101, 632)):
        barrel_band(g, x, 558, y1)
    g.bar("brass", 5, 1121, 553, 1136, 563, "sight", 0)
    g.bore(1148, 578, 6)
    g.bore(1148, 616, 6)
    g.grips((664, 630), (925, 646), 14, "cup")
    return g.aim((1148, 590), 735, 562)


def ml_long():
    g = matchlock(443)
    g.outline("walnut", 13, f"{STOCK_TOP} 752,367 1160,367 1160,386 1016,386 1016,395 1006,404 {STOCK_BELOW}")
    butt_plate(g)
    matchlock_guard(g)
    matchlock_lock(g)
    g.bar("charcoal", 9, 740, 349, 1238, 376, cut=6)
    g.bar("yellow", 13.7, 878, 376, 1006, 386, cut=0)
    barrel_band(g, 1164, 347, 378, 12)
    g.bar("brass", 7, 1160, 376, 1182, 385, cut=0)
    g.bar("brass", 5, 1148, 385, 1156, 396, cut=0)
    ramrod(g, 1016, 1211, 390)
    g.outline("charcoal", 7, "844,335 851,335 851,339 857,339 857,342 881,342 881,352 844,352", "sight", 0)
    g.bar("charcoal", 6, 1204, 343, 1224, 350, "sight", 0)
    g.bar("brass", 5, 1208, 336, 1223, 344, "sight", 0)
    g.bore(1238, 362.5, 5)
    g.grips((664, 398), (930, 404), 13, "cup")
    return g.aim((1238, 362.5), 735, 349)


def ml_blunderbuss():
    g = matchlock(658)
    g.outline("walnut", 13, f"{STOCK_TOP} 752,366 1022,366 1022,405 {STOCK_BELOW}")
    butt_plate(g)
    matchlock_guard(g)
    matchlock_lock(g)
    g.bar("charcoal", 10.8, 740, 347, 1040, 376, cut=7)
    barrel_band(g, 878, 342, 407)
    barrel_band(g, 984, 342, 407)
    g.bar("charcoal", 5, 1020, 389, 1031, 403, cut=0)
    for half, tall, x0, x1 in ((13, 19, 1037, 1050), (18, 25, 1046, 1070), (24, 33, 1064, 1092), (30, 41, 1084, 1108)):
        g.bar("brass", half, x0, 364 - tall, x1, 364 + tall, cut=6)
    g.flat("hole", 18, 1107, 340, 1108.6, 388)
    g.grips((664, 398), (945, 406), 13, "cup")
    return g.aim((1108, 364), 735, 347)


def ml_siege():
    g = matchlock(885)
    g.shift = 0, 0
    g.outline("walnut", 15, "468,1250 597,1250 600,1256 650,1249 655,1240 676,1240 676,1232 696,1232 696,1224 752,1224"
              " 752,1243 1025,1243 1025,1284 843,1284 843,1291 690,1291 680,1298 664,1300 660,1310 625,1322 600,1323"
              " 598,1333 580,1342 556,1342 555,1350 536,1352 525,1360 478,1360 468,1314")
    g.outline("brass", 13, "661,1240 661,1233 677,1233 677,1223 698,1223 698,1215 752,1215 752,1243 690,1243", band=0)
    g.outline("brass", 16, "467,1258 480,1249 484,1249 477,1262 477,1314 467,1314", band=0)
    g.bar("brass", 16, 476, 1313, 485, 1361, cut=0)
    with g.at(4, 886):
        matchlock_guard(g)
    with g.at(4, 879):
        matchlock_lock(g, "brass", "brass", 9)
    g.bar("walnut", 23, 690, 1243, 1025, 1287, cut=8)
    g.bar("brass", 22, 745, 1208, 1118, 1263, cut=11)
    for x, y1 in ((798, 1245), (878, 1290), (985, 1290)):
        g.bar("brass", 25, x, 1201, x + 20, y1, cut=10)
    g.bar("brass", 24, 1081, 1202, 1099, 1269, cut=11)
    g.bar("brass", 29, 1117, 1197, 1151, 1275, cut=13)
    g.bar("brass", 8, 1025, 1264, 1051, 1281, cut=0)
    g.outline("yellow", 16.4, "605,1259 636,1251 649,1315 619,1324", band=9)
    g.outline("red", 16, "531,1291 550,1290 550,1342 556,1342 555,1350 537,1352 531,1340", band=0)
    g.flat("hole", 15, 1150, 1219, 1151.6, 1253)
    g.outline("brass", 5, "1125,1190 1140,1190 1140,1199 1125,1199", "sight", 0)
    g.grips((664, 1284), (940, 1285), 16, "cup")
    return g.aim((1151, 1236), 735, 1208)


# ── 07 재미용

def fun(x, z, y):
    return Gun(0.062, x, z, y)


def toy_grip(g, foot=None):
    """앞으로 기운 어두운 손잡이. foot이 있으면 밑에 흰 받침을 댄다."""
    g.outline("charcoal", 14, "734,584 776,584 778,600 775,626 786,628 770,686 750,688 702,672 705,663 720,612 730,609")
    if foot:
        g.outline(foot, 16, "700,683 704,663 711,665 712,674 748,686 770,685 776,688 773,702 757,703", band=0)


def fun_potato():
    g = fun(770, 9.5, 320)
    g.bar("white", 32, 660, 223, 1036, 303, cut=19)
    g.bar("white", 26, 663, 231, 684, 294, cut=13)
    g.bar("tan", 41, 681, 212, 806, 312, cut=22)
    g.bar("tan", 41, 1028, 212, 1122, 312, cut=22)
    g.bar("yellow", 38, 910, 215, 960, 309, cut=21)
    for x, y in ((703, 243), (755, 262), (740, 281), (1055, 243), (1072, 282)):
        g.flat("brown", 41.3, x, y, x + 8, y + 8)
    g.flat("hole", 22, 1121, 240, 1122.6, 284)
    g.bar("brown", 16, 1108, 246, 1125, 278, "mag", 6)
    g.bar("charcoal", 13, 579, 229, 598, 326, cut=0)
    g.bar("charcoal", 9, 596, 243, 665, 274)
    g.outline("charcoal", 8, "597,273 642,273 642,282 630,290 622,300 615,313 597,313", band=0)
    g.outline("charcoal", 13, "729,308 775,308 775,320 771,350 779,354 765,400 772,402 768,412 757,412 715,398 730,345 738,342"
              " 738,333")
    g.bar("white", 12, 764, 300, 846, 320, cut=0)
    g.outline("white", 7, "770,318 777,318 777,346 818,346 818,318 833,318 833,348 828,348 828,354 770,354", band=0)
    g.outline("grey", 4, "791,318 797,318 799,340 804,343 795,343", band=0)
    g.bar("charcoal", 12, 922, 305, 954, 388)
    g.outline("charcoal", 7, "735,196 750,196 750,213 735,213", "sight", 0)
    g.grips((752, 352), (938, 346), 12, "fist")
    return g.aim((1122, 262), 740, 212)


def fun_slime():
    g = fun(773, 3.0, 596)
    g.outline("white", 20, "701,540 724,507 995,507 999,520 999,578 991,588 960,588 957,567 880,567 880,596 842,596 842,586"
              " 737,586 721,578 705,570 705,550", band=11)
    g.slots(20.6, 518, 551, (730, 736), (743, 749), (756, 763), material="grey")
    g.outline("charcoal", 7, "697,520 707,508 716,512 722,520 707,531", band=0)
    g.outline("charcoal", 9, "735,491 750,491 750,494 756,494 756,501 762,502 762,509 735,509", "sight", 0)
    g.outline("white", 6, "970,491 990,491 990,509 957,509 957,502 970,498", "sight", 0)
    g.bar("lime", 29, 778, 472, 890, 567, "mag", 9)
    g.outline("white", 29.5, "792,488 812,488 812,497 800,497 800,506 792,506", "mag", 0)
    g.bar("charcoal", 14, 878, 566, 962, 600)
    g.bar("lime", 21, 984, 519, 1020, 561)
    g.bore(1020, 540, 9)
    toy_grip(g, "white")
    g.outline("white", 8, "766,584 798,584 790,608 784,628 772,628 778,600", band=0)
    g.outline("white", 8, "772,619 835,619 835,610 841,606 841,594 858,594 858,618 848,628 772,628", band=0)
    g.outline("grey", 4, "800,585 812,585 818,613 808,613", band=0)
    g.grips((748, 632), (757, 670), 17, "cup")
    return g.aim((1020, 540), 745, 474)


def fun_air():
    g = fun(735, 12.0, 863)
    g.outline("white", 18, "633,812 660,812 660,806 684,806 700,787 872,787 872,875 862,882 785,882 785,863 683,863 683,850"
              " 633,849", band=9)
    g.flat("yellow", 18.7, 666, 805.5, 676, 851)
    g.flat("yellow", 18.7, 728, 830, 872.6, 842)
    g.flat("hole", 18.6, 705, 806, 778, 813)
    g.flat("hole", 18.6, 778, 797, 840, 819)
    g.flat("grey", 19, 781, 799, 838, 817, "bolt")
    g.bar("charcoal", 8, 700, 780, 870, 789, cut=0)
    g.outline("charcoal", 9, "711,773 716,767 735,767 735,774 746,776 746,788 711,788", "sight", 0)
    g.bar("white", 14, 862, 790, 1146, 824)
    g.bar("cyan", 15, 1144, 789.6, 1177, 824.4)
    g.bore(1177, 807, 7)
    g.bar("cyan", 19, 881, 830, 1108, 876, "mag", 11)
    g.bar("white", 8, 860, 846, 884, 876, cut=0)
    g.outline("charcoal", 21, "879,852 982,852 982,874 995,874 994,891 882,891", band=0)
    g.slots(21.6, 864, 887, *((902 + i * 15, 909 + i * 15) for i in range(4)), material="jet")
    g.bar("white", 8, 1113, 822, 1131, 865, cut=0)
    g.bar("white", 13, 1106, 843, 1143, 864)
    g.outline("white", 6, "1128,774 1146,774 1147,791 1115,791 1115,785 1128,781", "sight", 0)
    g.outline("charcoal", 12, "527,812 531,807 640,807 640,855 560,855 560,897 555,908 530,908 527,896", band=9)
    g.outline("charcoal", 8, "556,888 588,854 604,856 570,897 556,900", band=0)
    g.outline("charcoal", 13, "679,861 724,861 724,897 714,899 714,914 707,916 707,932 701,934 714,948 712,958 700,959 660,945"
              " 666,922 684,887 690,884 690,875")
    g.outline("white", 7.5, "724,861 739,861 739,890 768,890 773,886 773,861 787,861 787,888 780,890 780,897 724,897", band=0)
    g.outline("grey", 4, "740,861 747,861 754,886 747,886", band=0)
    g.grips((694, 900), (936, 891), 21, "cup")
    return g.aim((1177, 807), 725, 787)


def fun_popper():
    g = fun(765, 14.5, 1105)
    with g.at(44, 763):
        shotgun_stock(g, "charcoal", 513)
        g.flat("jet", 13.6, 526, 320, 529, 414)
    g.outline("white", 17, "726,1059 764,1041 885,1041 888,1108 860,1108 858,1105 736,1105", band=9)
    g.bar("charcoal", 8, 765, 1034, 885, 1043, cut=0)
    g.outline("charcoal", 9, "771,1021 788,1021 789,1028 801,1029 801,1042 766,1042 766,1035 771,1033", "sight", 0)
    g.flat("hole", 17.6, 803, 1050, 859, 1071)
    g.flat("grey", 18, 806, 1052, 857, 1069, "bolt")
    g.bar("white", 14, 883, 1043, 1122, 1075)
    g.bar("yellow", 15, 938, 1039, 960, 1082, cut=6)
    g.bar("yellow", 16, 1070, 1039, 1095, 1110, cut=6)
    g.bar("red", 15, 1121, 1042.5, 1148, 1075.5)
    g.bore(1148, 1059, 7)
    g.bar("white", 10, 883, 1083, 1092, 1104)
    g.bar("red", 11, 1090, 1081, 1109, 1105)
    g.outline("charcoal", 17, "932,1073 1052,1073 1052,1114 1046,1116 932,1116", band=0)
    g.slots(17.6, 1088, 1113, *((952 + i * 15, 960 + i * 15) for i in range(5)), material="jet")
    g.outline("white", 6, "1110,1026 1126,1026 1126,1044 1097,1044 1098,1037 1110,1033", "sight", 0)
    g.outline("white", 7.5, "743,1103 754,1103 754,1126 760,1128 783,1128 789,1122 789,1103 812,1103 801,1117 801,1126 795,1128"
              " 795,1136 751,1136 751,1128 743,1127", band=0)
    g.outline("grey", 4, "759,1103 765,1103 770,1125 763,1125 759,1115", band=0)
    g.grips((728, 1100), (992, 1116), 17, "cup")
    return g.aim((1148, 1059), 780, 1041)


def fun_dart():
    g = fun(791, 3.0, 1360)
    g.bar("white", 28, 716, 1285, 924, 1344, cut=11)
    g.bar("coral", 26, 905, 1292, 924, 1338, cut=9)
    g.bar("white", 34, 921, 1278, 1015, 1352, cut=15)
    g.bar("coral", 21, 993, 1294, 1029, 1336)
    g.bore(1029, 1315, 9)
    g.outline("coral", 28.8, "768,1296 780,1296 778,1305 811,1305 811,1318 766,1318", band=0)
    g.outline("coral", 18.5, "766,1284.4 783,1284.4 781,1290 767,1290", band=0)
    g.outline("coral", 28.8, "830,1305 877,1305 877,1333 848,1333 848,1324 830,1324", band=0)
    g.bar("coral", 16, 850, 1343, 921, 1369, "mag")
    g.bar("coral", 21, 674, 1288, 703, 1335, "bolt")
    g.bar("coral", 7, 701, 1303, 720, 1321, "bolt", 0)
    g.bar("white", 19, 788, 1233, 911, 1274, "sight")
    g.flat("hole", 9, 910, 1244, 911.6, 1262, "sight")
    g.bar("white", 10, 760, 1237, 783, 1287, "sight", 0)
    g.bar("grey", 7, 776, 1245, 790, 1262, "sight", 0)
    g.bar("white", 8, 805, 1272, 822, 1287, "sight", 0)
    g.bar("white", 8, 870, 1272, 886, 1287, "sight", 0)
    g.bar("coral", 9, 733, 1274, 760, 1287, "sight", 0)
    g.outline("coral", 7, "980,1262 1000,1262 1000,1280 968,1280 970,1272 980,1269", "sight", 0)
    with g.at(18, 759):
        toy_grip(g, "white")
    with g.at(18, 764):
        g.outline("white", 8, "738,576 842,576 842,589 798,589 790,608 784,628 772,628 778,600 766,592 738,592", band=0)
        g.outline("white", 8, "772,619 835,619 835,610 841,606 841,586 858,586 858,618 848,628 772,628", band=0)
    g.outline("coral", 5, "797,1352 818,1352 822,1379 809,1379", band=0)
    g.grips((766, 1392), (775, 1430), 17, "cup")
    return g.aim((1029, 1315), 745, 1285)


GUNS = {build.__name__: build for build in (
    p9_standard, p9_silent, p9_revolver, p9_burst, p9_rapid,
    s12_pump, s12_double, s12_slug, s12_auto, s12_wide,
    m9_standard, m9_rapid, m9_silent, m9_drum, m9_assault,
    r5_standard, r5_precise, r5_short, r5_burst, r5_heavy,
    d7_standard, d7_bolt, d7_light, d7_heavy, d7_silent,
    ml_standard, ml_twin, ml_long, ml_blunderbuss, ml_siege,
    fun_potato, fun_slime, fun_air, fun_popper, fun_dart)}
