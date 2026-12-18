"""Check native ELF segments and uncompressed library offsets in a built APK."""
import struct
import sys
import zipfile

PAGE_SIZE = 16384


def check_elf(data):
    if data[:4] != b"\x7fELF":
        raise ValueError("not an ELF file")
    endian = {1: "<", 2: ">"}[data[5]]
    if data[4] == 2:
        phoff = struct.unpack_from(endian + "Q", data, 32)[0]
        phsize, phnum = struct.unpack_from(endian + "HH", data, 54)
        phformat = endian + "IIQQQQQQ"
    elif data[4] == 1:
        phoff = struct.unpack_from(endian + "I", data, 28)[0]
        phsize, phnum = struct.unpack_from(endian + "HH", data, 42)
        phformat = endian + "IIIIIIII"
    else:
        raise ValueError("unknown ELF class")
    if phsize < struct.calcsize(phformat):
        raise ValueError("invalid program header size")
    loads = 0
    for index in range(phnum):
        header = struct.unpack_from(phformat, data, phoff + index * phsize)
        if header[0] != 1:  # PT_LOAD
            continue
        loads += 1
        offset, vaddr = (header[2], header[3]) if data[4] == 2 else (header[1], header[2])
        align = header[7]
        if align < PAGE_SIZE or align & (align - 1):
            raise ValueError("LOAD alignment is %#x; expected at least 0x4000" % align)
        if offset % PAGE_SIZE != vaddr % PAGE_SIZE:
            raise ValueError("LOAD offset and virtual address disagree modulo 16 KB")
    if not loads:
        raise ValueError("no LOAD segments")


def main(apk_path):
    checked = 0
    with zipfile.ZipFile(apk_path) as apk:
        for entry in apk.infolist():
            if not entry.filename.startswith("lib/") or not entry.filename.endswith(".so"):
                continue
            check_elf(apk.read(entry))
            if entry.compress_type == zipfile.ZIP_STORED:
                apk.fp.seek(entry.header_offset)
                header = apk.fp.read(30)
                name_size, extra_size = struct.unpack_from("<HH", header, 26)
                data_offset = entry.header_offset + 30 + name_size + extra_size
                if data_offset % PAGE_SIZE:
                    raise ValueError(entry.filename + ": uncompressed APK offset is not 16 KB aligned")
            print("PASS " + entry.filename)
            checked += 1
    if not checked:
        raise ValueError("APK contains no native libraries")
    print("Checked %d native libraries for 16 KB alignment." % checked)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: python check_apk_16kb.py path/to/app.apk")
    try:
        main(sys.argv[1])
    except (ValueError, KeyError, IndexError, struct.error, zipfile.BadZipFile) as error:
        sys.exit("FAIL: " + str(error))
