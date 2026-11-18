// Compares two sets of screenshots with the same file names (scripts/ui_snapshots.sh) and
// reports how many pixels changed in each, below a cropped-off status bar. Writes a diff image
// per changed screen into <after>/diff/: the after shot dimmed, changed pixels in red.
//
//   swift scripts/ui_diff.swift <before dir> <after dir> [status bar px, default 140]
import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

let args = CommandLine.arguments
guard args.count >= 3 else {
    print("usage: swift scripts/ui_diff.swift <before dir> <after dir> [status bar px]")
    exit(2)
}
let beforeDir = URL(fileURLWithPath: args[1])
let afterDir = URL(fileURLWithPath: args[2])
let cropTop = args.count > 3 ? Int(args[3])! : 140
let diffDir = afterDir.appendingPathComponent("diff")

/// RGBA8 pixels of a PNG, drawn into a known layout.
func pixels(_ url: URL) -> (width: Int, height: Int, data: [UInt8])? {
    guard let src = CGImageSourceCreateWithURL(url as CFURL, nil),
          let image = CGImageSourceCreateImageAtIndex(src, 0, nil) else { return nil }
    let w = image.width, h = image.height
    var data = [UInt8](repeating: 0, count: w * h * 4)
    let ctx = CGContext(
        data: &data, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
        space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
    )!
    ctx.draw(image, in: CGRect(x: 0, y: 0, width: w, height: h))
    return (w, h, data)
}

func writePNG(_ data: [UInt8], width: Int, height: Int, to url: URL) {
    var copy = data
    let ctx = CGContext(
        data: &copy, width: width, height: height, bitsPerComponent: 8, bytesPerRow: width * 4,
        space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
    )!
    let dest = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(dest, ctx.makeImage()!, nil)
    CGImageDestinationFinalize(dest)
}

let names = (try FileManager.default.contentsOfDirectory(atPath: beforeDir.path))
    .filter { $0.hasSuffix(".png") }
    .sorted()
var changedScreens = 0
for name in names {
    guard let a = pixels(beforeDir.appendingPathComponent(name)) else { continue }
    guard let b = pixels(afterDir.appendingPathComponent(name)) else {
        print(String(format: "%-28@ missing in after", name as NSString))
        changedScreens += 1
        continue
    }
    guard a.width == b.width, a.height == b.height else {
        print(String(format: "%-28@ size differs", name as NSString))
        changedScreens += 1
        continue
    }
    var changed = 0
    var minX = Int.max, minY = Int.max, maxX = -1, maxY = -1
    var out = [UInt8](repeating: 0, count: b.data.count)
    for y in 0..<b.height {
        for x in 0..<b.width {
            let i = (y * b.width + x) * 4
            var differs = false
            if y >= cropTop {
                for c in 0..<3 where abs(Int(a.data[i + c]) - Int(b.data[i + c])) > 2 { differs = true }
            }
            if differs {
                changed += 1
                minX = min(minX, x); maxX = max(maxX, x); minY = min(minY, y); maxY = max(maxY, y)
                out[i] = 255; out[i + 1] = 0; out[i + 2] = 0; out[i + 3] = 255
            } else {
                for c in 0..<3 { out[i + c] = UInt8(Int(b.data[i + c]) / 4 + 191) }
                out[i + 3] = 255
            }
        }
    }
    if changed == 0 {
        print(String(format: "%-28@ identical", name as NSString))
    } else {
        changedScreens += 1
        try? FileManager.default.createDirectory(at: diffDir, withIntermediateDirectories: true)
        writePNG(out, width: b.width, height: b.height, to: diffDir.appendingPathComponent(name))
        print(String(format: "%-28@ %7d px changed, box x %d–%d, y %d–%d", name as NSString, changed, minX, maxX, minY, maxY))
    }
}
print("\(names.count - changedScreens) of \(names.count) identical")
