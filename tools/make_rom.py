"""Builds a tiny iNES test ROM: blue screen, green while a button is held, red while A is held."""
import sys
code, labels, fix = bytearray(), {}, []
def op(*b): code.extend(b)
def lab(n): labels[n] = 0xC000 + len(code)
def rel(opc, n): code.extend([opc, 0]); fix.append(('r', len(code) - 1, n))
def absj(opc, n): code.extend([opc, 0, 0]); fix.append(('a', len(code) - 2, n))
lab('reset'); op(0x78, 0xD8, 0xA2, 0xFF, 0x9A, 0xA9, 0, 0x8D, 0, 0x20, 0x8D, 1, 0x20)
for w in ('v1', 'v2'): lab(w); op(0x2C, 2, 0x20); rel(0x10, w)
lab('loop'); op(0xA9, 1, 0x8D, 0x16, 0x40, 0xA9, 0, 0x8D, 0x16, 0x40, 0xA2, 8, 0xA9, 0, 0x85, 0)
lab('rd'); op(0xAD, 0x16, 0x40, 0x4A, 0x26, 0, 0xCA); rel(0xD0, 'rd')
lab('vw'); op(0x2C, 2, 0x20); rel(0x10, 'vw')
op(0xA9, 0x3F, 0x8D, 6, 0x20, 0xA9, 0, 0x8D, 6, 0x20, 0xA5, 0); rel(0xF0, 'blue'); rel(0x30, 'red')
op(0xA9, 0x2A); absj(0x4C, 'set')
lab('red'); op(0xA9, 0x16); absj(0x4C, 'set')
lab('blue'); op(0xA9, 0x12)
lab('set'); op(0x8D, 7, 0x20, 0xA9, 0, 0x8D, 6, 0x20, 0x8D, 6, 0x20, 0xA9, 0x0A, 0x8D, 1, 0x20); absj(0x4C, 'loop')
lab('rti'); op(0x40)
for kind, at, n in fix:
    t = labels[n]
    if kind == 'a': code[at], code[at + 1] = t & 0xFF, t >> 8
    else:
        d = t - (0xC000 + at + 1); assert -128 <= d <= 127; code[at] = d & 0xFF
prg = bytearray(16384); prg[:len(code)] = code
for i, n in ((0x3FFA, 'rti'), (0x3FFC, 'reset'), (0x3FFE, 'rti')): prg[i], prg[i + 1] = labels[n] & 0xFF, labels[n] >> 8
open(sys.argv[1], 'wb').write(b'NES\x1a\x01\x01' + bytes(10) + prg + bytes(8192))
