export default function PrivacyPage() {
  return (
    <main className="mx-auto max-w-3xl px-6 py-12">
      <article className="space-y-6 rounded-3xl border border-pink-200 bg-white p-8 shadow-sm">
        <h1 className="text-2xl font-bold text-[#1F0416]">
          Privacy Policy / Chính Sách Quyền Riêng Tư — InLove
        </h1>
        <p className="text-sm text-[#4A1934]">Last updated / Cập nhật: 2026-11-29</p>
        <section className="space-y-2 text-sm leading-relaxed text-[#4A1934]">
          <h2 className="text-base font-semibold text-[#1F0416]">1. English Summary</h2>
          <p>
            InLove stores your personal diary photos and private partner notes locally on your device.
            When you sign in and opt into online couple pairing, we process your account UID, email
            (for authentication), couple pairing invite, anniversary start date, device timezone &amp;
            country code (to deliver localized reminders at your chosen hour), and store purchase
            receipts (to verify InLove Pro entitlements and prevent unauthorized subscription sharing).
          </p>
          <p>
            Free tier users may see privacy-respecting ads governed by Google UMP / Apple ATT
            consent. You can delete your account and cloud data anytime inside the app under
            Settings &rarr; Delete Account, or follow the guide at <code>/delete-account</code>.
          </p>
        </section>
        <section className="space-y-2 border-t border-pink-100 pt-4 text-sm leading-relaxed text-[#4A1934]">
          <h2 className="text-base font-semibold text-[#1F0416]">2. Tóm tắt Tiếng Việt</h2>
          <p>
            InLove lưu ảnh kỷ niệm và ghi chú riêng tư trực tiếp trên thiết bị của bạn. Khi bạn đăng
            nhập và dùng tính năng ghép đôi trực tuyến, hệ thống chỉ xử lý UID, email đăng nhập, mã
            ghép đôi, ngày bắt đầu yêu, múi giờ và quốc gia thiết bị (để gửi nhắc nhở đúng giờ địa
            phương) cùng thông tin xác thực giao dịch InLove Pro (nhằm bảo vệ quyền lợi và chống lạm
            dụng khôi phục gói).
          </p>
        </section>
      </article>
    </main>
  );
}
