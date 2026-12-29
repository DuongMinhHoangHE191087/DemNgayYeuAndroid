#if canImport(CoreGraphics) && canImport(CoreText)
import CoreGraphics
import CoreText
import Foundation

/// Draws a board with CoreGraphics + CoreText only (plan A39). Mirrors the Android BoardBitmapRenderer (T19):
/// background, visible elements in draw order, frame on top. The context MUST be y-down (the caller flips it with
/// `translateBy(0, height)` + `scaleBy(1, -1)`); shared by the app (SwiftUI Canvas) and the widget.
public enum BoardCGRenderer {
    public static func draw(in ctx: CGContext, doc: BoardDoc, now: Date, size: CGFloat) {
        let nowMs = Int64((now.timeIntervalSince1970 * 1000).rounded(.down))
        let scale = size / 1024
        ctx.saveGState()
        defer { ctx.restoreGState() }
        ctx.setFillColor(color(BoardPolicy.backgroundColor(doc.background)))
        ctx.fill(CGRect(x: 0, y: 0, width: size, height: size))
        if doc.background == "slate_green" {
            let step = size / 8
            ctx.saveGState()
            ctx.setStrokeColor(CGColor(red: 1, green: 1, blue: 1, alpha: 0.055))
            ctx.setLineWidth(max(1, scale * 1.5))
            for i in 1..<8 {
                let offset = CGFloat(i) * step
                ctx.move(to: CGPoint(x: offset, y: 0))
                ctx.addLine(to: CGPoint(x: offset, y: size))
                ctx.move(to: CGPoint(x: 0, y: offset))
                ctx.addLine(to: CGPoint(x: size, y: offset))
            }
            ctx.strokePath()
            ctx.restoreGState()
        }
        for entry in BoardExpiry.ordered(BoardExpiry.visible(doc, nowMs: nowMs)) {
            ctx.saveGState()
            switch entry.element.t {
            case BoardElementType.stroke: drawStroke(ctx, entry.element, scale)
            case BoardElementType.text: drawText(ctx, entry.element, scale)
            case BoardElementType.icon: drawIcon(ctx, entry.element, scale)
            default: break
            }
            ctx.restoreGState()
        }
        ctx.saveGState()
        drawFrame(ctx, BoardPolicy.frameStyle(doc.frameId), size: size, scale: scale)
        ctx.restoreGState()
    }

    static func color(_ hex: String?, alpha: CGFloat = 1) -> CGColor {
        let c = BoardPolicy.rgb(hex) ?? [255, 255, 255]
        return CGColor(red: CGFloat(c[0]) / 255, green: CGFloat(c[1]) / 255, blue: CGFloat(c[2]) / 255, alpha: alpha)
    }

    // MARK: strokes

    private static func drawStroke(_ ctx: CGContext, _ e: BoardElement, _ scale: CGFloat) {
        let pts = StrokeCodec.decode(e.p ?? "").map { CGPoint(x: CGFloat($0.x) * scale, y: CGFloat($0.y) * scale) }
        guard let first = pts.first, let last = pts.last else { return }
        let base = CGFloat(BoardPolicy.strokeWidthUnit(e.w ?? 1)) * scale
        let hex = e.c ?? "#FFFFFF"
        let brush = e.b ?? "pen"
        let width = brush == "marker" ? base * 1.6 : base

        if pts.count == 1 {
            ctx.setFillColor(color(hex, alpha: brush == "marker" ? 0.6 : 1))
            ctx.fillEllipse(in: CGRect(x: first.x - width / 2, y: first.y - width / 2, width: width, height: width))
            return
        }
        let path = CGMutablePath()
        path.move(to: first)
        for i in 1..<pts.count {
            // quad smoothing through segment midpoints, like Path.quadTo on Android
            let prev = pts[i - 1]
            path.addQuadCurve(to: CGPoint(x: (prev.x + pts[i].x) / 2, y: (prev.y + pts[i].y) / 2), control: prev)
        }
        path.addLine(to: last)
        ctx.setLineJoin(.round)
        ctx.setLineCap(.round)

        func stroke(_ c: CGColor, width w: CGFloat) {
            ctx.addPath(path)
            ctx.setStrokeColor(c)
            ctx.setLineWidth(w)
            ctx.strokePath()
        }
        switch brush {
        case "marker":
            ctx.setLineCap(.square)
            stroke(color(hex, alpha: 0x99 / 255.0), width: width)
        case "neon":
            ctx.saveGState()
            ctx.setShadow(offset: .zero, blur: base * 2.5, color: color(hex))
            stroke(color(hex), width: base)
            ctx.restoreGState()
            stroke(color("#FFFFFF"), width: max(base * 0.4, 0.5))
        case "chalk":
            // ponytail: CoreGraphics has no DiscretePathEffect; a short dash pattern gives the dusty look
            ctx.setLineCap(.butt)
            ctx.setLineDash(phase: 0, lengths: [base * 0.9, base * 0.3])
            stroke(color(hex, alpha: 0xCC / 255.0), width: base)
        default:
            stroke(color(hex), width: base)
        }
    }

    // MARK: text and emoji

    private struct Glyphs {
        let line: CTLine
        let width: CGFloat
        let ascent: CGFloat
        let descent: CGFloat
    }

    private static func glyphs(_ text: String, fontName: String, fontSize: CGFloat, color: CGColor) -> Glyphs {
        let font = CTFontCreateWithName(fontName as CFString, max(fontSize, 1), nil)
        let attrs: [NSAttributedString.Key: Any] = [
            NSAttributedString.Key(kCTFontAttributeName as String): font,
            NSAttributedString.Key(kCTForegroundColorAttributeName as String): color,
        ]
        let line = CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: attrs) as CFAttributedString)
        var ascent: CGFloat = 0
        var descent: CGFloat = 0
        var leading: CGFloat = 0
        let width = CTLineGetTypographicBounds(line, &ascent, &descent, &leading)
        return Glyphs(line: line, width: CGFloat(width), ascent: ascent, descent: descent)
    }

    /// Draws centred on `center`, rotated by `degrees`; flips the glyphs back upright inside a y-down context.
    private static func drawGlyphs(_ ctx: CGContext, _ g: Glyphs, at center: CGPoint, degrees: Int = 0) {
        ctx.saveGState()
        ctx.translateBy(x: center.x, y: center.y)
        if degrees != 0 { ctx.rotate(by: CGFloat(degrees) * .pi / 180) }
        ctx.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
        ctx.textPosition = CGPoint(x: -g.width / 2, y: (g.ascent - g.descent) / 2)
        CTLineDraw(g.line, ctx)
        ctx.restoreGState()
    }

    private static func drawText(_ ctx: CGContext, _ e: BoardElement, _ scale: CGFloat) {
        guard let s = e.s, !s.isEmpty, let x = e.x, let y = e.y else { return }
        let px = CGFloat(BoardPolicy.textSizeUnit(e.size ?? 1)) * scale
        let font = e.f == "serif" ? "Georgia" : "SnellRoundhand"
        let g = glyphs(s, fontName: font, fontSize: px, color: color(e.c))
        drawGlyphs(ctx, g, at: CGPoint(x: CGFloat(x) * scale, y: CGFloat(y) * scale))
    }

    private static func drawIcon(_ ctx: CGContext, _ e: BoardElement, _ scale: CGFloat) {
        guard let k = e.k, let x = e.x, let y = e.y else { return }
        let px = CGFloat(BoardPolicy.iconSizeUnit(e.size ?? 1)) * scale
        let g = glyphs(k, fontName: "AppleColorEmoji", fontSize: px, color: color("#FFFFFF"))
        drawGlyphs(ctx, g, at: CGPoint(x: CGFloat(x) * scale, y: CGFloat(y) * scale), degrees: e.r ?? 0)
    }

    // MARK: frame

    private static func drawFrame(_ ctx: CGContext, _ style: BoardFrameStyle, size: CGFloat, scale: CGFloat) {
        let w = CGFloat(style.widthUnits) * scale
        guard w > 0, let primary = style.colors.first else { return }
        let rect = CGRect(x: 0, y: 0, width: size, height: size)
        let radius = min(CGFloat(style.cornerUnits) * scale, size / 2)

        func ring(inset: CGFloat) -> CGPath {
            let r = rect.insetBy(dx: inset, dy: inset)
            let cr = max(0, min(radius - inset / 2, r.width / 2))
            return CGPath(roundedRect: r, cornerWidth: cr, cornerHeight: cr, transform: nil)
        }
        func stroke(_ path: CGPath, _ c: CGColor, width lw: CGFloat, dash: [CGFloat] = []) {
            ctx.saveGState()
            ctx.addPath(path)
            ctx.setStrokeColor(c)
            ctx.setLineWidth(lw)
            ctx.setLineDash(phase: 0, lengths: dash)
            ctx.strokePath()
            ctx.restoreGState()
        }
        let main = ring(inset: w / 2)
        let dash = [w * 1.5, w * 0.8]

        if style.id == "sunset", style.colors.count > 1 {
            ctx.saveGState()
            ctx.addPath(main)
            ctx.setLineWidth(w)
            ctx.replacePathWithStrokedPath()
            ctx.clip()
            let colors = [color(style.colors[0]), color(style.colors[1])] as CFArray
            if let grad = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors, locations: [0, 1]) {
                ctx.drawLinearGradient(grad, start: .zero, end: CGPoint(x: size, y: size), options: [])
            }
            ctx.restoreGState()
        } else if style.doubleLine {
            let thin = w / 3
            stroke(ring(inset: thin / 2), color(primary), width: thin)
            stroke(ring(inset: w - thin / 2), color(primary), width: thin)
        } else if style.dashed {
            if style.colors.count > 1 {
                stroke(main, color(primary), width: w)
                stroke(main, color(style.colors[1]), width: w, dash: dash)
            } else {
                stroke(main, color(primary), width: w, dash: dash)
            }
        } else {
            if style.id == "neon_pink" {
                ctx.saveGState()
                ctx.setShadow(offset: .zero, blur: w * 1.5, color: color(primary))
                stroke(main, color(primary), width: w)
                ctx.restoreGState()
            } else {
                stroke(main, color(primary), width: w)
            }
            if style.colors.count > 1 {
                stroke(main, color(style.colors[1], alpha: 0.7), width: w * 0.3)
            }
        }

        if let motif = style.motif {
            let g = glyphs(motif, fontName: "Helvetica", fontSize: w * 1.2, color: color(primary))
            let r = rect.insetBy(dx: w / 2, dy: w / 2)
            let perimeter = 2 * (r.width + r.height)
            var d: CGFloat = 0
            while d < perimeter {
                drawGlyphs(ctx, g, at: perimeterPoint(r, d))
                d += w * 2
            }
        }
    }

    /// Point at distance `d` along the rectangle outline, clockwise from the top-left corner.
    private static func perimeterPoint(_ r: CGRect, _ d: CGFloat) -> CGPoint {
        if d < r.width { return CGPoint(x: r.minX + d, y: r.minY) }
        let d2 = d - r.width
        if d2 < r.height { return CGPoint(x: r.maxX, y: r.minY + d2) }
        let d3 = d2 - r.height
        if d3 < r.width { return CGPoint(x: r.maxX - d3, y: r.maxY) }
        return CGPoint(x: r.minX, y: r.maxY - (d3 - r.width))
    }
}
#endif
