import InLoveIosCore
import SwiftUI

/// Couple board editor (T22, UNVERIFIED: written without a macOS build). Present it as a full-screen cover or sheet;
/// the Home card and the app-entry wiring come later. Pro locks present PaywallView from this view's own hierarchy (the app-level paywall sheet cannot show above the board sheet).
struct CoupleBoardView: View {
    @EnvironmentObject var env: AppEnvironment
    let relIdProvider: @MainActor () -> String?

    var body: some View {
        CoupleBoardContent(env: env, relIdProvider: relIdProvider)
    }
}

@MainActor
private struct CoupleBoardContent: View {
    @ObservedObject var env: AppEnvironment
    @StateObject private var vm: CoupleBoardViewModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase

    @State private var livePoints: [CGPoint] = []
    @State private var moving = false
    @State private var showTextAlert = false
    @State private var showEmojiSheet = false
    @State private var showPaywall = false
    @State private var paywallAfterEmoji = false
    @State private var textInput = ""
    @State private var textPoint = QPoint(512, 512)
    @State private var boardSide: CGFloat = 1

    init(env: AppEnvironment, relIdProvider: @escaping @MainActor () -> String?) {
        _env = ObservedObject(wrappedValue: env)
        _vm = StateObject(wrappedValue: CoupleBoardViewModel(
            isEnglish: env.isEnglish,
            relIdProvider: relIdProvider,
            isPro: { [weak env] in env?.isPro ?? false }
        ))
    }

    private var t: BoardL10n { BoardL10n(isEnglish: env.isEnglish) }

    var body: some View {
        NavigationStack {
            Group {
                if vm.isPaired { editor } else { notPaired }
            }
            .background(InLoveColors.softBlush.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { dismiss() } label: { Image(systemName: "xmark") }
                        .inLoveTapTarget()
                        .accessibilityLabel(t("board.close"))
                }
                ToolbarItem(placement: .principal) {
                    Text(t("board.title"))
                        .font(.custom("Dancing Script", size: 24, relativeTo: .title2))
                        .foregroundStyle(InLoveColors.deepPlum)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { Task { await vm.saveKeepsake() } } label: {
                        Image(systemName: vm.isPro ? "heart.text.square" : "lock.fill")
                    }
                    .inLoveTapTarget()
                    .accessibilityLabel(t("board.keepsake"))
                }
            }
        }
        .tint(InLoveColors.rose)
        .onAppear {
            env.adManager.enterSacredZone(.coupleBoard)
            vm.l10n = t
            vm.start()
        }
        .onDisappear {
            env.adManager.exitSacredZone(.coupleBoard)
            vm.stop()
        }
        .task(id: vm.isPaired) {
            if vm.isPaired { await BoardPushRegistrar.requestPermissionAndRegister() }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { vm.refreshIdentity() }
        }
        .onChange(of: env.isEnglish) { _, _ in vm.l10n = t }
        .onChange(of: vm.paywallRequested) { _, requested in
            guard requested else { return }
            vm.paywallRequested = false
            // A sheet cannot present another sheet while it is up: close the emoji picker, then open the paywall on its dismiss.
            if showEmojiSheet {
                paywallAfterEmoji = true
                showEmojiSheet = false
            } else {
                showPaywall = true
            }
        }
        .overlay(alignment: .bottom) { toast }
        .alert(t("board.text"), isPresented: $showTextAlert) {
            TextField(t("board.text_hint"), text: $textInput)
            Button(t("board.add")) {
                vm.addText(textInput, x: textPoint.x, y: textPoint.y)
                textInput = ""
            }
            Button(t("board.close"), role: .cancel) { textInput = "" }
        }
        .sheet(isPresented: $showEmojiSheet, onDismiss: {
            if paywallAfterEmoji {
                paywallAfterEmoji = false
                showPaywall = true
            }
        }) { emojiSheet }
        .sheet(isPresented: $showPaywall) {
            PaywallView().environmentObject(env)
        }
    }

    // MARK: states

    private var notPaired: some View {
        VStack(spacing: 16) {
            Image(systemName: "heart.slash").font(.largeTitle).foregroundStyle(InLoveColors.outline)
            Text(t("board.not_paired"))
                .font(InLoveTypography.serifHeadline)
                .foregroundStyle(InLoveColors.deepPlum)
                .multilineTextAlignment(.center)
            Button(t("board.close")) { dismiss() }.buttonStyle(InLovePrimaryButtonStyle())
        }
        .padding(InLoveMetrics.screenMargin)
    }

    private var toast: some View {
        Group {
            if let m = vm.message {
                Text(m)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(InLoveColors.pearl)
                    .padding(.horizontal, 16).padding(.vertical, 10)
                    .background(Capsule().fill(InLoveColors.deepPlum))
                    .padding(.bottom, 24)
                    .onTapGesture { vm.message = nil }
                    .task(id: m) {
                        try? await Task.sleep(nanoseconds: 3_000_000_000)
                        if vm.message == m { vm.message = nil }
                    }
            }
        }
    }

    // MARK: editor

    private var editor: some View {
        ScrollView {
            VStack(spacing: 12) {
                board
                if vm.draft.elements.isEmpty {
                    Text(t("board.empty")).font(.footnote).foregroundStyle(InLoveColors.subtlePlum)
                }
                reactionsRow
                Text(t("board.expiry_note")).font(.caption).foregroundStyle(InLoveColors.subtlePlum)
                toolsRow
                optionsRow
                pickersRow
                sendButton
            }
            .padding(.horizontal, InLoveMetrics.screenMargin)
            .padding(.vertical, 12)
        }
    }

    private var board: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            Canvas { ctx, size in
                let s = min(size.width, size.height)
                // The Canvas context is already y-down, as BoardCGRenderer expects.
                ctx.withCGContext { cg in
                    BoardCGRenderer.draw(in: cg, doc: vm.draft, now: vm.renderNow, size: s)
                }
                drawLiveStroke(&ctx, scale: s / 1024)
            }
            .frame(width: side, height: side)
            .contentShape(Rectangle())
            .gesture(drag(side: side))
            .onAppear { boardSide = side }
            .onChange(of: side) { _, v in boardSide = v }
            .accessibilityLabel(t("board.title"))
        }
        .aspectRatio(1, contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    private func drawLiveStroke(_ ctx: inout GraphicsContext, scale: CGFloat) {
        guard vm.tool == .pen, let first = livePoints.first else { return }
        let w = CGFloat(BoardPolicy.strokeWidthUnit(vm.width)) * scale
        var path = Path()
        path.move(to: first)
        livePoints.dropFirst().forEach { path.addLine(to: $0) }
        let color = boardColor(vm.color)
        if livePoints.count == 1 {
            ctx.fill(Path(ellipseIn: CGRect(x: first.x - w / 2, y: first.y - w / 2, width: w, height: w)), with: .color(color))
        } else {
            ctx.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: w, lineCap: .round, lineJoin: .round))
        }
    }

    private func units(_ p: CGPoint, side: CGFloat) -> QPoint {
        QPoint(
            StrokeCodec.quantize(Float(p.x), extent: Float(side)),
            StrokeCodec.quantize(Float(p.y), extent: Float(side))
        )
    }

    private func drag(side: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 0)
            .onChanged { value in
                switch vm.tool {
                case .pen: livePoints.append(value.location)
                case .move:
                    let q = units(value.location, side: side)
                    if !moving {
                        moving = true
                        vm.beginMove(x: q.x, y: q.y)
                    } else {
                        vm.updateMove(x: q.x, y: q.y)
                    }
                default: break
                }
            }
            .onEnded { value in
                let q = units(value.location, side: side)
                switch vm.tool {
                case .pen:
                    vm.addStroke(livePoints.map { units($0, side: side) })
                    livePoints = []
                case .move:
                    vm.endMove()
                    moving = false
                case .eraser: vm.erase(x: q.x, y: q.y)
                case .text:
                    textPoint = q
                    showTextAlert = true
                case .icon: vm.addIcon(x: q.x, y: q.y)
                }
            }
    }

    // MARK: reactions

    private var reactionsRow: some View {
        HStack(spacing: 8) {
            if let partner = vm.partnerReaction {
                Text(t.partnerReacted(partner)).font(.footnote).foregroundStyle(InLoveColors.subtlePlum)
            }
            Spacer(minLength: 0)
            ForEach(BoardPolicy.widgetReactions, id: \.self) { e in
                Button { Task { await vm.react(e) } } label: {
                    Text(e).font(.title2)
                        .padding(4)
                        .background(Circle().fill(vm.myReaction == e ? InLoveColors.surfaceContainerHigh : .clear))
                }
                .inLoveTapTarget()
                .accessibilityLabel(e)
            }
        }
    }

    // MARK: tools

    private func icon(_ tool: BoardTool) -> String {
        switch tool {
        case .pen: return "pencil.tip"
        case .eraser: return "eraser"
        case .text: return "textformat"
        case .icon: return "face.smiling"
        case .move: return "arrow.up.and.down.and.arrow.left.and.right"
        }
    }

    private func label(_ tool: BoardTool) -> String {
        t("board." + (tool == .pen ? "pen" : tool.rawValue))
    }

    private var toolsRow: some View {
        HStack(spacing: 4) {
            ForEach(BoardTool.allCases) { tool in
                Button {
                    vm.tool = tool
                    if tool == .icon { showEmojiSheet = true }
                } label: {
                    Image(systemName: icon(tool))
                        .foregroundStyle(vm.tool == tool ? InLoveColors.pearl : InLoveColors.deepPlum)
                        .frame(maxWidth: .infinity, minHeight: InLoveMetrics.minTapTarget)
                        .background(
                            RoundedRectangle(cornerRadius: InLoveMetrics.buttonCornerRadius)
                                .fill(vm.tool == tool ? InLoveColors.rose : InLoveColors.pearl)
                        )
                }
                .accessibilityLabel(label(tool))
            }
            roundButton("arrow.uturn.backward", t("board.undo"), enabled: vm.canUndo) { vm.undo() }
            roundButton("arrow.uturn.forward", t("board.redo"), enabled: vm.canRedo) { vm.redo() }
        }
    }

    private func roundButton(_ system: String, _ name: String, enabled: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: system).frame(minWidth: InLoveMetrics.minTapTarget, minHeight: InLoveMetrics.minTapTarget)
        }
        .disabled(!enabled)
        .accessibilityLabel(name)
    }

    private func swatch(_ hex: String, locked: Bool) -> some View {
        Button { vm.selectColor(hex) } label: {
            Circle().fill(boardColor(hex))
                .frame(width: 28, height: 28)
                .overlay(Circle().stroke(vm.color == hex ? InLoveColors.rose : InLoveColors.cardBorder, lineWidth: 3))
                .overlay { if locked { lockBadge } }
                .frame(minWidth: InLoveMetrics.minTapTarget, minHeight: InLoveMetrics.minTapTarget)
        }
        .accessibilityLabel(locked ? "\(hex) \(t("board.pro_only"))" : hex)
    }

    private var lockBadge: some View {
        Image(systemName: "lock.fill").font(.system(size: 11)).foregroundStyle(InLoveColors.vipGoldText)
    }

    /// Free colors, then the Pro swatches the owner gets by tapping a lock (the locked tap opens the paywall).
    private var optionsRow: some View {
        VStack(alignment: .leading, spacing: 4) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 0) {
                    ForEach(BoardPolicy.freeColors, id: \.self) { swatch($0, locked: false) }
                    ForEach(BoardPolicy.proColors, id: \.self) { swatch($0, locked: !vm.isPro) }
                }
            }
            HStack(spacing: 4) {
                ForEach(1...5, id: \.self) { w in
                    chip("\(w)", selected: vm.width == w, locked: !BoardPolicy.freeWidths.contains(w) && !vm.isPro) {
                        vm.selectWidth(w)
                    }
                }
                Spacer(minLength: 8)
                ForEach(BoardPolicy.freeBrushes + BoardPolicy.proBrushes, id: \.self) { b in
                    chip(b, selected: vm.brush == b, locked: !BoardPolicy.freeBrushes.contains(b) && !vm.isPro) {
                        vm.selectBrush(b)
                    }
                }
            }
        }
    }

    private func chip(_ title: String, selected: Bool, locked: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 2) {
                Text(title).font(.footnote.weight(.semibold))
                if locked { lockBadge }
            }
            .padding(.horizontal, 10)
            .frame(minWidth: InLoveMetrics.minTapTarget, minHeight: InLoveMetrics.minTapTarget)
            .foregroundStyle(selected ? InLoveColors.pearl : InLoveColors.deepPlum)
            .background(Capsule().fill(selected ? InLoveColors.rose : InLoveColors.pearl))
        }
    }

    // MARK: frame, background, send

    private var pickersRow: some View {
        HStack(spacing: 8) {
            Menu {
                ForEach(BoardPolicy.freeFrames + BoardPolicy.proFrames, id: \.self) { id in
                    Button { vm.setFrame(id) } label: {
                        Label(id, systemImage: BoardPolicy.isProFrame(id) && !vm.isPro ? "lock.fill" : (vm.draft.frameId == id ? "checkmark" : "square.dashed"))
                    }
                }
            } label: { pickerLabel("rectangle.dashed", t("board.frame")) }
            Menu {
                ForEach(BoardPolicy.freeBackgrounds + BoardPolicy.proBackgrounds, id: \.self) { id in
                    Button { vm.setBackground(id) } label: {
                        Label(id, systemImage: BoardPolicy.isProBackground(id) && !vm.isPro ? "lock.fill" : (vm.draft.background == id ? "checkmark" : "circle"))
                    }
                }
            } label: { pickerLabel("paintpalette", t("board.background")) }
        }
    }

    private func pickerLabel(_ system: String, _ title: String) -> some View {
        Label(title, systemImage: system)
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(InLoveColors.deepPlum)
            .frame(maxWidth: .infinity, minHeight: InLoveMetrics.minTapTarget)
            .background(RoundedRectangle(cornerRadius: InLoveMetrics.buttonCornerRadius).fill(InLoveColors.pearl))
    }

    private var sendButton: some View {
        Button { Task { await vm.send() } } label: {
            Text(vm.isSending ? t("board.sending") : t("board.send"))
        }
        .buttonStyle(InLovePrimaryButtonStyle())
        .disabled(!vm.hasUnsent || vm.isSending)
        .opacity(!vm.hasUnsent || vm.isSending ? 0.5 : 1)
    }

    // MARK: emoji sheet

    private var emojiSheet: some View {
        NavigationStack {
            ScrollView {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 48))], spacing: 4) {
                    ForEach(BoardPolicy.freeEmoji, id: \.self) { emojiCell($0, locked: false) }
                    ForEach(BoardPolicy.proEmoji, id: \.self) { emojiCell($0, locked: !vm.isPro) }
                }
                .padding(InLoveMetrics.screenMargin)
            }
            .navigationTitle(t("board.icon"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) { Button(t("board.ok")) { showEmojiSheet = false } }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func emojiCell(_ e: String, locked: Bool) -> some View {
        Button {
            vm.selectEmoji(e)
            if !locked { showEmojiSheet = false }
        } label: {
            Text(e).font(.title)
                .frame(minWidth: InLoveMetrics.minTapTarget, minHeight: InLoveMetrics.minTapTarget)
                .overlay(alignment: .topTrailing) { if locked { lockBadge } }
                .background(RoundedRectangle(cornerRadius: 10).fill(vm.emoji == e ? InLoveColors.surfaceContainerHigh : .clear))
        }
    }
}

/// "#RRGGBB" -> Color (white when malformed).
private func boardColor(_ hex: String) -> Color {
    Color(hex: UInt32(hex.dropFirst(), radix: 16) ?? 0xFFFFFF)
}
