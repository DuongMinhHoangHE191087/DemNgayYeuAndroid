export default function DeleteAccountPage() {
  return (
    <main className="mx-auto max-w-3xl px-6 py-12">
      <article className="space-y-6 rounded-3xl border border-pink-200 bg-white p-8 shadow-sm">
        <h1 className="text-2xl font-bold text-[#1F0416]">
          Account &amp; Data Deletion / Xóa Tài Khoản &amp; Dữ Liệu — InLove
        </h1>
        <section className="space-y-2 text-sm leading-relaxed text-[#4A1934]">
          <h2 className="text-base font-semibold text-[#1F0416]">In-App Deletion (Recommended)</h2>
          <ol className="list-decimal space-y-1 pl-5">
            <li>Open the InLove app on Android or iOS and sign in.</li>
            <li>Go to <strong>Settings &rarr; Security &amp; Legal &rarr; Request account &amp; data deletion</strong>.</li>
            <li>Re-authenticate and confirm deletion. Your Firebase Auth account, couple links, device push tokens, and profile data are permanently purged.</li>
          </ol>
        </section>
        <section className="space-y-2 border-t border-pink-100 pt-4 text-sm leading-relaxed text-[#4A1934]">
          <h2 className="text-base font-semibold text-[#1F0416]">Hướng dẫn xóa trên ứng dụng</h2>
          <ol className="list-decimal space-y-1 pl-5">
            <li>Mở ứng dụng InLove trên Android hoặc iOS và đăng nhập.</li>
            <li>Vào <strong>Cài đặt &rarr; Bảo mật &amp; Pháp lý &rarr; Yêu cầu xóa tài khoản &amp; dữ liệu</strong>.</li>
            <li>Xác nhận lại đăng nhập để xóa vĩnh viễn tài khoản, liên kết ghép đôi và token thông báo.</li>
          </ol>
        </section>
      </article>
    </main>
  );
}
