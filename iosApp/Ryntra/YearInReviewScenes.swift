import CoreGraphics
import SwiftUI

/// Each story's colours. `base` fills the screen, `shapes` paint its scene, `ink` is the
/// text and `accent` marks what matters. Light bases get dark ink, the way the bold
/// year-end recaps alternate.
struct RecapPalette {
    let base: Color
    let shapes: [Color]
    let accent: Color
    let ink: Color

    private static let modrinth = Color(hex: 0x1BD96A)
    private static let lime = Color(hex: 0xC6F432)
    private static let night = Color(hex: 0x0A0A0C)

    static let intro = RecapPalette(base: night, shapes: [modrinth, lime, Color(hex: 0x0E8F4F)], accent: modrinth, ink: .white)
    static let downloads = RecapPalette(base: lime, shapes: [Color(hex: 0x0B3D20), modrinth, Color(hex: 0x0E8F4F)], accent: Color(hex: 0x0B3D20), ink: Color(hex: 0x07140C))
    static let rhythm = RecapPalette(base: Color(hex: 0x4B21E0), shapes: [Color(hex: 0xFF4FD8), Color(hex: 0x8F6BFF), Color(hex: 0x1E0A6E)], accent: Color(hex: 0xFFB3EF), ink: .white)
    static let topProject = RecapPalette(base: Color(hex: 0xFF5A1F), shapes: [Color(hex: 0xFFC233), Color(hex: 0xFF8A3D), Color(hex: 0x7A1A00)], accent: Color(hex: 0x2B0A00), ink: Color(hex: 0x1A0600))
    static let ranking = RecapPalette(base: Color(hex: 0x0A1B3D), shapes: [Color(hex: 0x00B8FF), Color(hex: 0x00E5C3), Color(hex: 0x3D5AFE)], accent: Color(hex: 0x00E5C3), ink: .white)
    static let reach = RecapPalette(base: Color(hex: 0xFF3CAC), shapes: [Color(hex: 0x7A0F4F), Color(hex: 0xFFC2E6), Color(hex: 0x2B86C5)], accent: Color(hex: 0x3D0026), ink: Color(hex: 0x22000F))
    static let releases = RecapPalette(base: Color(hex: 0x0E0F0C), shapes: [lime, modrinth, Color(hex: 0x0B5A2E)], accent: lime, ink: .white)
    static let newProjects = RecapPalette(
        base: Color(hex: 0xFFD452),
        shapes: [Color(hex: 0xFF5E62), Color(hex: 0x7C4DFF), modrinth, Color(hex: 0x00B8FF)],
        accent: Color(hex: 0xB3261E),
        ink: Color(hex: 0x1A1200)
    )
    static let contributions = RecapPalette(
        base: Color(hex: 0x1C0B3A),
        shapes: [Color(hex: 0xB388FF), Color(hex: 0x7C4DFF), Color(hex: 0x3A1D8C)],
        accent: Color(hex: 0xB388FF),
        ink: .white
    )
    static let earnings = RecapPalette(base: Color(hex: 0x053B2A), shapes: [Color(hex: 0xFFC233), Color(hex: 0x2AF598), Color(hex: 0x0B5A40)], accent: Color(hex: 0x2AF598), ink: .white)
    static let summary = RecapPalette(base: night, shapes: [modrinth, Color(hex: 0x7C4DFF), Color(hex: 0xFF5A1F)], accent: modrinth, ink: .white)
}

private extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}

/// The art behind each story. Every scene says something about its figure (arrows fall
/// for downloads, waves run for the months, light falls on the project of the year) and
/// moves slowly on its own clock; with reduced motion it holds one still frame.
enum RecapScene {
    case burst, poster, arrows, waves, spotlight, podium, ripples, blocks, confetti, orbits
}

struct RecapBackdrop: View {
    let palette: RecapPalette
    let scene: RecapScene
    let isAnimated: Bool

    @State private var start = Date()

    // Late enough that ripples and confetti have spread out on the still frame
    private static let stillFrameSeconds = 4.0

    var body: some View {
        Group {
            if isAnimated {
                TimelineView(.animation) { timeline in
                    Canvas { context, size in
                        let t = Self.stillFrameSeconds + timeline.date.timeIntervalSince(start)
                        RecapSceneDrawing(context: context, size: size, palette: palette, t: t).draw(scene)
                    }
                }
            } else {
                // Also what ImageRenderer gets for the shared card
                Canvas { context, size in
                    RecapSceneDrawing(context: context, size: size, palette: palette, t: Self.stillFrameSeconds).draw(scene)
                }
            }
        }
        .ignoresSafeArea()
    }
}

private struct RecapSceneDrawing {
    let context: GraphicsContext
    let size: CGSize
    let palette: RecapPalette
    let t: Double

    private var unit: CGFloat { min(size.width, size.height) }
    private var p: RecapPalette { palette }

    private func at(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
        CGPoint(x: size.width * x, y: size.height * y)
    }

    func draw(_ scene: RecapScene) {
        let bounds = Path(CGRect(origin: .zero, size: size))
        context.fill(bounds, with: .color(p.base))
        switch scene {
        case .burst: drawBurst()
        case .poster: drawSeal(center: at(0.98, 0.4), radius: unit * 0.62)
        case .arrows: drawArrows()
        case .waves: drawWaves()
        case .spotlight: drawSpotlight()
        case .podium: drawPodium()
        case .ripples: drawRipples()
        case .blocks: drawBlocks()
        case .confetti: drawConfetti()
        case .orbits: drawOrbits()
        }
        context.fill(bounds, with: .radialGradient(
            Gradient(colors: [.clear, .black.opacity(0.22)]),
            center: at(0.5, 0.5),
            startRadius: 0,
            endRadius: hypot(size.width, size.height) * 0.6
        ))
        if let recapGrain {
            var grain = context
            grain.opacity = 0.07
            grain.fill(bounds, with: .tiledImage(recapGrain))
        }
    }

    // MARK: Shapes

    private func circle(_ center: CGPoint, _ radius: CGFloat) -> Path {
        Path(ellipseIn: CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2))
    }

    private func fill(_ path: Path, _ color: Color) {
        context.fill(path, with: .color(color))
    }

    private func ring(_ center: CGPoint, _ radius: CGFloat, _ color: Color, width: CGFloat) {
        context.stroke(circle(center, radius), with: .color(color), lineWidth: width)
    }

    /// A soft many-lobed seal, the shape bold recap posters keep coming back to.
    private func cookie(_ center: CGPoint, radius: CGFloat, lobes: Double, depth: Double, rotation: Double) -> Path {
        var path = Path()
        let steps = 180
        for step in 0...steps {
            let angle = 2 * Double.pi * Double(step) / Double(steps)
            let r = radius * CGFloat(1 + depth * cos(lobes * angle))
            let point = CGPoint(x: center.x + r * CGFloat(cos(angle + rotation)), y: center.y + r * CGFloat(sin(angle + rotation)))
            if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        path.closeSubpath()
        return path
    }

    private func sparkle(_ center: CGPoint, _ radius: CGFloat) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: center.x, y: center.y - radius))
        path.addQuadCurve(to: CGPoint(x: center.x + radius, y: center.y), control: center)
        path.addQuadCurve(to: CGPoint(x: center.x, y: center.y + radius), control: center)
        path.addQuadCurve(to: CGPoint(x: center.x - radius, y: center.y), control: center)
        path.addQuadCurve(to: CGPoint(x: center.x, y: center.y - radius), control: center)
        path.closeSubpath()
        return path
    }

    private func sparkles(_ color: Color, _ spots: [CGPoint], scale: CGFloat = 1) {
        for (index, spot) in spots.enumerated() {
            let twinkle = 0.5 + 0.5 * sin(t * 1.7 + Double(index) * 1.9)
            let radius = unit * 0.03 * scale * CGFloat(0.55 + 0.45 * twinkle)
            fill(sparkle(at(spot.x, spot.y), radius), color.opacity(0.3 + 0.6 * twinkle))
        }
    }

    private func rotated(by degrees: Double, around pivot: CGPoint) -> GraphicsContext {
        var copy = context
        copy.translateBy(x: pivot.x, y: pivot.y)
        copy.rotate(by: .degrees(degrees))
        copy.translateBy(x: -pivot.x, y: -pivot.y)
        return copy
    }

    // MARK: Scenes

    private func drawBurst() {
        drawSeal()
        fill(cookie(at(0.08, 0.1), radius: unit * 0.15, lobes: 8, depth: 0.1, rotation: -t * 0.3), p.shapes[2])
        var dot = at(0.86, 0.16)
        dot.y += CGFloat(sin(t * 1.1)) * unit * 0.02
        fill(circle(dot, unit * 0.035), p.shapes[1])
    }

    /// The big rotating seal, in the corner unless a layout asks for it elsewhere.
    private func drawSeal(center: CGPoint? = nil, radius requestedRadius: CGFloat? = nil) {
        let big = center ?? at(1.02, 1.04)
        let radius = requestedRadius ?? unit * 0.58
        for ringIndex in 1...3 {
            let wobble = CGFloat(sin(t * 0.8 + Double(ringIndex))) * unit * 0.012
            ring(big, radius * (1.08 + 0.16 * CGFloat(ringIndex)) + wobble, p.ink.opacity(0.09), width: unit * 0.004)
        }
        context.fill(
            cookie(big, radius: radius, lobes: 12, depth: 0.055, rotation: t * 0.1),
            with: .linearGradient(
                Gradient(colors: [p.shapes[1], p.shapes[0]]),
                startPoint: CGPoint(x: big.x - radius, y: big.y - radius),
                endPoint: big
            )
        )
        ring(big, radius * 0.62, p.base.opacity(0.2), width: unit * 0.03)
        ring(big, radius * 0.36, p.base.opacity(0.2), width: unit * 0.03)
        sparkles(p.ink, [CGPoint(x: 0.72, y: 0.1), CGPoint(x: 0.18, y: 0.32), CGPoint(x: 0.9, y: 0.48), CGPoint(x: 0.42, y: 0.9)])
    }

    private func drawArrows() {
        let tray = at(0.1, 1.02)
        fill(circle(tray, unit * 0.5), p.shapes[1])
        ring(tray, unit * 0.68, p.shapes[0].opacity(0.25), width: unit * 0.012)
        ring(tray, unit * 0.84, p.shapes[0].opacity(0.15), width: unit * 0.012)

        let spacing = size.height * 0.26
        let length = size.height * 0.11
        let style = StrokeStyle(lineWidth: unit * 0.05, lineCap: .round, lineJoin: .round)
        for (column, x) in ([0.14, 0.38, 0.62, 0.86] as [CGFloat]).enumerated() {
            let speed = size.height * (0.05 + 0.022 * CGFloat(column % 3))
            let offset = (CGFloat(t) * speed + CGFloat(column) * spacing * 0.41).truncatingRemainder(dividingBy: spacing)
            var y = offset - spacing
            while y < size.height + spacing {
                let top = CGPoint(x: size.width * x, y: y)
                let tip = CGPoint(x: top.x, y: top.y + length)
                let wing = length * 0.4
                var arrow = Path()
                arrow.move(to: top)
                arrow.addLine(to: tip)
                arrow.move(to: CGPoint(x: tip.x - wing, y: tip.y - wing))
                arrow.addLine(to: tip)
                arrow.addLine(to: CGPoint(x: tip.x + wing, y: tip.y - wing))
                context.stroke(arrow, with: .color(p.shapes[0].opacity(0.12)), style: style)
                y += spacing
            }
        }
    }

    private func drawWaves() {
        var disc = at(1.05, 0.5)
        disc.y += CGFloat(sin(t * 0.4)) * unit * 0.03
        fill(circle(disc, unit * 0.55), p.shapes[2])
        fill(circle(at(0.04, 0.42), unit * 0.18), p.shapes[0].opacity(0.35))
        let style = StrokeStyle(lineWidth: unit * 0.02, lineCap: .round)
        for band in [0.05, 0.79] as [CGFloat] {
            for ribbon in 0..<5 {
                let baseline = size.height * (band + CGFloat(ribbon) * 0.036)
                let amplitude = size.height * 0.024
                let frequency = 1.3 + Double(ribbon) * 0.17
                var wave = Path()
                let steps = 64
                for step in 0...steps {
                    let x = size.width * CGFloat(step) / CGFloat(steps)
                    let phase = Double(x / size.width) * 2 * Double.pi * frequency + t * (1.1 + Double(ribbon) * 0.13) + Double(ribbon) * 0.7
                    let point = CGPoint(x: x, y: baseline + amplitude * CGFloat(sin(phase)))
                    if step == 0 { wave.move(to: point) } else { wave.addLine(to: point) }
                }
                let color = ribbon % 2 == 0 ? p.shapes[0] : p.shapes[1]
                context.stroke(wave, with: .color(color.opacity(0.95 - Double(ribbon) * 0.14)), style: style)
            }
        }
    }

    private func drawSpotlight() {
        let origin = at(0.5, -0.14)
        let length = size.height * 1.5
        let sway = sin(t * 0.35) * 0.12
        let rays = 11
        let spread = 1.9
        let width = 0.075
        for ray in 0..<rays {
            let angle = Double.pi / 2 - spread / 2 + spread * Double(ray) / Double(rays - 1) + sway
            var beam = Path()
            beam.move(to: origin)
            beam.addLine(to: CGPoint(x: origin.x + CGFloat(cos(angle - width)) * length, y: origin.y + CGFloat(sin(angle - width)) * length))
            beam.addLine(to: CGPoint(x: origin.x + CGFloat(cos(angle + width)) * length, y: origin.y + CGFloat(sin(angle + width)) * length))
            beam.closeSubpath()
            context.fill(beam, with: .radialGradient(
                Gradient(colors: [p.shapes[0].opacity(0.6), p.shapes[0].opacity(0)]),
                center: origin,
                startRadius: 0,
                endRadius: length
            ))
        }
        let sun = at(0.8, 0.3)
        let radius = unit * 0.2 * CGFloat(1 + 0.03 * sin(t * 1.2))
        fill(circle(sun, radius * 1.25), p.shapes[1])
        fill(circle(sun, radius), p.shapes[0])
        ring(sun, radius * 1.6, p.shapes[2].opacity(0.3), width: unit * 0.006)
        ring(sun, radius * 2, p.shapes[2].opacity(0.18), width: unit * 0.006)
        sparkles(p.ink, [CGPoint(x: 0.12, y: 0.2), CGPoint(x: 0.64, y: 0.12), CGPoint(x: 0.9, y: 0.62), CGPoint(x: 0.2, y: 0.86)])
    }

    private func drawPodium() {
        let stripe = unit * 0.07
        let period = stripe * 2.4
        let shift = (CGFloat(t) * unit * 0.03).truncatingRemainder(dividingBy: period)
        let reach = hypot(size.width, size.height)
        let center = at(0.5, 0.5)
        let striped = rotated(by: -28, around: center)
        var x = -reach + shift
        while x < reach {
            striped.fill(Path(CGRect(x: center.x + x, y: center.y - reach, width: stripe, height: reach * 2)), with: .color(p.shapes[0].opacity(0.07)))
            x += period
        }
        // Second, first and third place, left to right, the way podiums stand
        let places: [(x: CGFloat, height: CGFloat, color: Color)] = [(0.26, 0.1, p.shapes[0]), (0.5, 0.15, p.shapes[1]), (0.74, 0.07, p.shapes[2])]
        let blockWidth = size.width * 0.22
        for (index, place) in places.enumerated() {
            let rise = size.height * place.height * CGFloat(0.94 + 0.06 * sin(t * 0.9 + Double(index)))
            let block = CGRect(x: size.width * place.x - blockWidth / 2, y: size.height - rise, width: blockWidth, height: rise + unit * 0.05)
            fill(Path(roundedRect: block, cornerRadius: unit * 0.035), place.color)
        }
        sparkles(p.shapes[1], [CGPoint(x: 0.5, y: 0.78), CGPoint(x: 0.84, y: 0.14), CGPoint(x: 0.1, y: 0.3)], scale: 1.2)
    }

    private func drawRipples() {
        let gap = unit * 0.065
        var dots = Path()
        var y = gap / 2
        while y < size.height {
            var x = gap / 2
            while x < size.width {
                dots.addEllipse(in: CGRect(x: x - unit * 0.0045, y: y - unit * 0.0045, width: unit * 0.009, height: unit * 0.009))
                x += gap
            }
            y += gap
        }
        fill(dots, p.ink.opacity(0.12))

        let source = at(0.84, 0.86)
        let waves = 7
        for index in 0..<waves {
            let phase = (t * 0.14 + Double(index) / Double(waves)).truncatingRemainder(dividingBy: 1)
            ring(source, unit * 0.1 + CGFloat(phase) * unit * 1.35, p.ink.opacity((1 - phase) * 0.45), width: unit * 0.008)
        }
        fill(circle(source, unit * 0.15 * CGFloat(1 + 0.05 * sin(t * 2))), p.shapes[1])
        fill(circle(source, unit * 0.07), p.shapes[0])

        let echo = at(0.1, 0.12)
        for index in 0..<3 {
            let phase = (t * 0.2 + Double(index) / 3).truncatingRemainder(dividingBy: 1)
            ring(echo, unit * 0.03 + CGFloat(phase) * unit * 0.3, p.shapes[0].opacity((1 - phase) * 0.5), width: unit * 0.006)
        }
        fill(circle(echo, unit * 0.03), p.shapes[0])
    }

    private func drawBlocks() {
        let edge = unit * 0.085
        let origin = at(0.7, 0.1)
        // Stack heights on a 3x3 grid, drawn back to front
        let stacks = [[3, 2, 1], [2, 1, 0], [1, 0, 1]]
        let cells = (0..<3).flatMap { i in (0..<3).map { j in (i, j) } }.sorted { $0.0 + $0.1 < $1.0 + $1.1 }
        for (i, j) in cells {
            let height = stacks[i][j]
            for level in 0...height {
                let bob = level == height ? CGFloat(sin(t * 1.3 + Double(i) + Double(j) * 1.7)) * edge * 0.12 : 0
                let top = CGPoint(
                    x: origin.x + CGFloat(i - j) * edge * 0.866,
                    y: origin.y + CGFloat(i + j) * edge * 0.5 - CGFloat(level) * edge + bob
                )
                cube(top, edge: edge)
            }
        }
        let loose: [(x: CGFloat, y: CGFloat, scale: CGFloat)] = [(0.14, 0.84, 0.9), (0.9, 0.9, 0.6), (0.1, 0.14, 0.5), (0.5, 0.94, 0.45)]
        for (index, block) in loose.enumerated() {
            var top = at(block.x, block.y)
            top.y += CGFloat(sin(t * 0.9 + Double(index) * 2.1)) * unit * 0.025
            cube(top, edge: edge * block.scale)
        }
    }

    /// An isometric block whose top face is centred on `top`.
    private func cube(_ top: CGPoint, edge: CGFloat) {
        let dx = edge * 0.866
        let half = edge * 0.5
        func face(_ points: [CGPoint]) -> Path {
            var path = Path()
            path.addLines(points)
            path.closeSubpath()
            return path
        }
        let north = CGPoint(x: top.x, y: top.y - half)
        let east = CGPoint(x: top.x + dx, y: top.y)
        let south = CGPoint(x: top.x, y: top.y + half)
        let west = CGPoint(x: top.x - dx, y: top.y)
        func down(_ point: CGPoint) -> CGPoint { CGPoint(x: point.x, y: point.y + edge) }
        fill(face([west, south, down(south), down(west)]), p.shapes[1])
        fill(face([east, south, down(south), down(east)]), p.shapes[2])
        let roof = face([north, east, south, west])
        fill(roof, p.shapes[0])
        context.stroke(roof, with: .color(p.base.opacity(0.25)), lineWidth: edge * 0.03)
    }

    private func drawConfetti() {
        let star = at(0.84, 0.16)
        rotated(by: t * 18, around: star).fill(sparkle(star, unit * 0.2), with: .color(p.shapes[0]))
        fill(circle(at(-0.05, 0.98), unit * 0.34), p.shapes[1])
        ring(at(-0.05, 0.98), unit * 0.46, p.shapes[1].opacity(0.3), width: unit * 0.012)
        let travel = size.height * 1.2
        for piece in recapConfetti {
            let y = (piece.start * travel + CGFloat(t) * piece.speed * size.height).truncatingRemainder(dividingBy: travel) - size.height * 0.1
            let x = piece.x * size.width + CGFloat(sin(t * 1.2 + piece.phase)) * unit * 0.03
            let side = unit * piece.size
            let color = p.shapes[piece.color % p.shapes.count].opacity(0.85)
            let position = CGPoint(x: x, y: y)
            let spun = rotated(by: (t * piece.spin + piece.phase) * 57.3, around: position)
            if piece.isRound {
                spun.fill(circle(position, side / 2), with: .color(color))
            } else {
                let rect = CGRect(x: x - side / 2, y: y - side * 0.3, width: side, height: side * 0.6)
                spun.fill(Path(roundedRect: rect, cornerRadius: side * 0.12), with: .color(color))
            }
        }
    }

    private func drawOrbits() {
        let core = at(0.72, 0.26)
        context.fill(circle(core, unit * 0.7), with: .radialGradient(
            Gradient(colors: [p.shapes[1].opacity(0.3), .clear]),
            center: core,
            startRadius: 0,
            endRadius: unit * 0.7
        ))
        let tilted = rotated(by: -18, around: core)
        for orbit in 0..<3 {
            let rx = unit * (0.3 + CGFloat(orbit) * 0.15)
            let ry = rx * 0.38
            tilted.stroke(
                Path(ellipseIn: CGRect(x: core.x - rx, y: core.y - ry, width: rx * 2, height: ry * 2)),
                with: .color(p.shapes[1].opacity(0.25)),
                lineWidth: unit * 0.004
            )
            for coinIndex in 0..<2 {
                let angle = t * (0.5 - Double(orbit) * 0.12) + Double(coinIndex) * Double.pi + Double(orbit)
                let depth = (sin(angle) + 1) / 2
                let position = CGPoint(x: core.x + CGFloat(cos(angle)) * rx, y: core.y + CGFloat(sin(angle)) * ry)
                coin(in: tilted, position, unit * 0.035 * CGFloat(0.7 + 0.5 * depth))
            }
        }
        coin(in: context, core, unit * 0.1 * CGFloat(1 + 0.03 * sin(t * 1.4)))
        sparkles(p.shapes[0], [CGPoint(x: 0.12, y: 0.12), CGPoint(x: 0.9, y: 0.6), CGPoint(x: 0.3, y: 0.9)])
    }

    private func coin(in context: GraphicsContext, _ center: CGPoint, _ radius: CGFloat) {
        let gold = p.shapes[0]
        context.fill(circle(CGPoint(x: center.x + radius * 0.12, y: center.y + radius * 0.12), radius), with: .color(.black.opacity(0.3)))
        context.fill(circle(center, radius), with: .color(gold))
        context.stroke(circle(center, radius * 0.7), with: .color(.black.opacity(0.22)), lineWidth: radius * 0.13)
        context.fill(circle(CGPoint(x: center.x - radius * 0.38, y: center.y - radius * 0.38), radius * 0.22), with: .color(.white.opacity(0.4)))
    }
}

private struct RecapConfettiPiece {
    let x: CGFloat
    let start: CGFloat
    let speed: CGFloat
    let size: CGFloat
    let spin: Double
    let phase: Double
    let isRound: Bool
    let color: Int
}

/// A fixed shower, the same on every open, from a small seeded generator.
private let recapConfetti: [RecapConfettiPiece] = {
    var seed: UInt64 = 11
    func next() -> Double {
        seed = seed &* 6364136223846793005 &+ 1442695040888963407
        return Double(seed >> 11) / Double(1 << 53)
    }
    return (0..<40).map { _ in
        RecapConfettiPiece(
            x: CGFloat(next()),
            start: CGFloat(next()),
            speed: CGFloat(0.04 + next() * 0.06),
            size: CGFloat(0.018 + next() * 0.022),
            spin: (next() - 0.5) * 3,
            phase: next() * 6.28,
            isRound: next() < 0.25,
            color: Int(next() * 4)
        )
    }
}()

/// Film grain, tiled from one small noise texture built once.
private let recapGrain: Image? = {
    let side = 160
    var pixels = [UInt8](repeating: 0, count: side * side * 4)
    for index in 0..<(side * side) where Bool.random() {
        let value: UInt8 = Bool.random() ? 255 : 0
        pixels[index * 4] = value
        pixels[index * 4 + 1] = value
        pixels[index * 4 + 2] = value
        pixels[index * 4 + 3] = 255
    }
    let provider = CGDataProvider(data: Data(pixels) as CFData)
    guard let provider,
          let image = CGImage(
              width: side,
              height: side,
              bitsPerComponent: 8,
              bitsPerPixel: 32,
              bytesPerRow: side * 4,
              space: CGColorSpaceCreateDeviceRGB(),
              bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue),
              provider: provider,
              decode: nil,
              shouldInterpolate: false,
              intent: .defaultIntent
          ) else { return nil }
    return Image(decorative: image, scale: 1)
}()
