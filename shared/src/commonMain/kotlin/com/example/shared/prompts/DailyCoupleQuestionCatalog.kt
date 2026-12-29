package com.example.shared.prompts

/** Categories organizing the bilingual daily couple prompt deck. */
enum class DailyQuestionCategory(val labelVi: String, val labelEn: String) {
  MEMORY("Kỷ niệm", "Memories"),
  APPRECIATION("Trân trọng", "Appreciation"),
  PLAYFUL("Vui nhộn", "Playful"),
  FUTURE("Tương lai", "Future"),
  DEEP_TALK("Thấu hiểu", "Deep talk"),
}

/** One curated bilingual couple question entry. */
data class DailyCoupleQuestion(
  val id: String,
  val category: DailyQuestionCategory,
  val promptVi: String,
  val promptEn: String,
)

/**
 * Pure KMP catalog for the Daily Couple Question loop and landmark relationship milestones.
 * Zero platform dependencies so Android and iOS share identical rotation and milestone math.
 */
object DailyCoupleQuestionCatalog {

  val QUESTIONS: List<DailyCoupleQuestion> = listOf(
    DailyCoupleQuestion("q01", DailyQuestionCategory.MEMORY, "Khoảnh khắc đầu tiên khiến hai bạn nhận ra mình thích đối phương là gì?", "What was the very first moment you realized you liked each other?"),
    DailyCoupleQuestion("q02", DailyQuestionCategory.MEMORY, "Buổi hẹn hò đầu tiên của hai đứa có chi tiết nào khiến bạn nhớ mãi?", "Which detail from your very first date still makes you smile?"),
    DailyCoupleQuestion("q03", DailyQuestionCategory.MEMORY, "Món ăn chung đầu tiên hai bạn cùng thưởng thức là gì?", "What was the first meal you shared together?"),
    DailyCoupleQuestion("q04", DailyQuestionCategory.MEMORY, "Chuyến đi hoặc buổi dạo chơi nào khiến hai bạn thấy gắn kết nhất?", "Which trip or simple walk together made you feel closest?"),
    DailyCoupleQuestion("q05", DailyQuestionCategory.MEMORY, "Bức ảnh chụp chung nào hai bạn thích ngắm lại nhất và vì sao?", "Which photo of the two of you is your favorite to revisit, and why?"),
    DailyCoupleQuestion("q06", DailyQuestionCategory.MEMORY, "Lần nào người ấy làm bạn bật cười giữa một ngày mệt mỏi?", "When did your partner make you laugh right in the middle of a tough day?"),
    DailyCoupleQuestion("q07", DailyQuestionCategory.MEMORY, "Bài hát nào vừa vang lên là bạn nghĩ ngay đến người ấy?", "Which song immediately makes you think of your partner?"),
    DailyCoupleQuestion("q08", DailyQuestionCategory.MEMORY, "Món quà nhỏ nào tuy giản dị nhưng khiến bạn nhớ mãi?", "What small, simple gift from them do you still treasure?"),
    DailyCoupleQuestion("q09", DailyQuestionCategory.MEMORY, "Kỷ niệm ngày mưa nào của hai bạn đáng nhớ nhất?", "What is your favorite rainy-day memory together?"),
    DailyCoupleQuestion("q10", DailyQuestionCategory.MEMORY, "Lần đầu tiên hai bạn nắm tay nhau diễn ra ở đâu?", "Where were you the very first time you held hands?"),
    DailyCoupleQuestion("q11", DailyQuestionCategory.MEMORY, "Lời chúc hoặc tin nhắn cũ nào của đối phương bạn vẫn nhớ?", "Which old message or note from your partner do you still remember?"),
    DailyCoupleQuestion("q12", DailyQuestionCategory.MEMORY, "Buổi tối bình yên nhất của hai bạn trong tháng vừa rồi là lúc nào?", "What was your calmest evening together over the past month?"),
    DailyCoupleQuestion("q13", DailyQuestionCategory.MEMORY, "Có thói quen chung nào hai bạn vô tình giữ từ ngày mới quen không?", "What shared habit have you kept since the early days together?"),

    DailyCoupleQuestion("q14", DailyQuestionCategory.APPRECIATION, "Hôm nay người ấy có hành động nhỏ nào khiến bạn thấy ấm lòng?", "What small thing did your partner do lately that warmed your heart?"),
    DailyCoupleQuestion("q15", DailyQuestionCategory.APPRECIATION, "Điểm tính cách nào ở người ấy khiến bạn cảm thấy an toàn nhất?", "Which trait in your partner makes you feel most safe and understood?"),
    DailyCoupleQuestion("q16", DailyQuestionCategory.APPRECIATION, "Nếu gửi một lời cảm ơn ngắn ngay lúc này cho nửa kia, bạn sẽ viết gì?", "If you sent a one-line thank-you to your partner right now, what would it say?"),
    DailyCoupleQuestion("q17", DailyQuestionCategory.APPRECIATION, "Điều gì ở đối phương càng bên nhau lâu bạn càng quý?", "What quality in your partner do you appreciate even more as time goes on?"),
    DailyCoupleQuestion("q18", DailyQuestionCategory.APPRECIATION, "Cách quan tâm nào của người ấy chạm đến bạn nhiều nhất?", "Which way your partner shows care means the most to you?"),
    DailyCoupleQuestion("q19", DailyQuestionCategory.APPRECIATION, "Bạn tự hào nhất về sự cố gắng gần đây nào của người ấy?", "What recent effort by your partner makes you proud of them?"),
    DailyCoupleQuestion("q20", DailyQuestionCategory.APPRECIATION, "Khi bạn im lặng hoặc mệt, người ấy thường làm gì giúp bạn dịu lại?", "When you are quiet or tired, what does your partner do that helps?"),
    DailyCoupleQuestion("q21", DailyQuestionCategory.APPRECIATION, "Có điều gì người ấy làm cho bạn mỗi ngày mà bạn muốn khen hôm nay?", "What everyday thing your partner does deserves appreciation today?"),
    DailyCoupleQuestion("q22", DailyQuestionCategory.APPRECIATION, "Khoảnh khắc nào gần đây bạn thấy hai đứa thật sự là một đội?", "When did you recently feel like the two of you are truly a team?"),
    DailyCoupleQuestion("q23", DailyQuestionCategory.APPRECIATION, "Nụ cười hoặc ánh mắt lúc nào của người ấy khiến bạn thấy bình yên?", "When does your partner's smile or look bring you the most peace?"),
    DailyCoupleQuestion("q24", DailyQuestionCategory.APPRECIATION, "Điều bạn học được từ nửa kia giúp bản thân tốt hơn là gì?", "What have you learned from your partner that helped you grow?"),
    DailyCoupleQuestion("q25", DailyQuestionCategory.APPRECIATION, "Ai thường là người nhớ những chi tiết nhỏ nhặt của nhau hơn?", "Who tends to remember the tiny details about each other better?"),
    DailyCoupleQuestion("q26", DailyQuestionCategory.APPRECIATION, "Nếu chấm điểm sự lắng nghe của hai bạn tuần này, bạn muốn khen điều gì?", "Looking at how you listened to each other this week, what went well?"),

    DailyCoupleQuestion("q27", DailyQuestionCategory.PLAYFUL, "Nếu tối nay có 2 tiếng rảnh bất ngờ không điện thoại, hai bạn sẽ làm gì?", "If you had 2 free phone-free hours tonight, what would you do together?"),
    DailyCoupleQuestion("q28", DailyQuestionCategory.PLAYFUL, "Biệt danh đáng yêu hoặc buồn cười nhất hai bạn từng đặt cho nhau là gì?", "What is the funniest or sweetest nickname you have given each other?"),
    DailyCoupleQuestion("q29", DailyQuestionCategory.PLAYFUL, "Nếu cùng mở một quán nhỏ chung, hai bạn sẽ bán món gì?", "If you opened a tiny cafe or shop together, what would you serve?"),
    DailyCoupleQuestion("q30", DailyQuestionCategory.PLAYFUL, "Đồ ăn vặt nửa đêm nào cả hai có thể đồng ý ngay lập tức?", "What late-night snack can both of you agree on in five seconds?"),
    DailyCoupleQuestion("q31", DailyQuestionCategory.PLAYFUL, "Ai là người hay nhắn tin trước mỗi sáng hoặc ngủ gật trước mỗi tối?", "Who usually texts good morning first or falls asleep first at night?"),
    DailyCoupleQuestion("q32", DailyQuestionCategory.PLAYFUL, "Nếu chọn một bộ phim xem lại cùng nhau cuối tuần này, bạn chọn phim gì?", "If you picked one movie to rewatch together this weekend, which one?"),
    DailyCoupleQuestion("q33", DailyQuestionCategory.PLAYFUL, "Điều ngộ nghĩnh nhất mà chỉ hai bạn mới hiểu khi nhìn nhau là gì?", "What funny inside joke do only the two of you understand with one look?"),
    DailyCoupleQuestion("q34", DailyQuestionCategory.PLAYFUL, "Nếu đổi vai cho nhau một ngày, phần nào sẽ khiến đối phương bất ngờ nhất?", "If you swapped roles for a day, what part of your day would surprise them?"),
    DailyCoupleQuestion("q35", DailyQuestionCategory.PLAYFUL, "Chuyến đi ngẫu hứng không cần lên lịch kỹ tiếp theo nên đi đâu?", "Where should your next spontaneous no-agenda outing go?"),
    DailyCoupleQuestion("q36", DailyQuestionCategory.PLAYFUL, "Nếu phải chọn một màu sắc đại diện cho hai bạn tuần này, đó là màu gì?", "If you picked one color to represent your week together, what would it be?"),
    DailyCoupleQuestion("q37", DailyQuestionCategory.PLAYFUL, "Thói quen dễ thương nào của đối phương khiến bạn hay trêu nhất?", "What cute habit of your partner do you love teasing them about?"),
    DailyCoupleQuestion("q38", DailyQuestionCategory.PLAYFUL, "Cuối tuần lý tưởng gồm ăn sáng, đi dạo và buổi tối sẽ trông ra sao?", "What does an ideal weekend morning, afternoon, and evening look like for you two?"),
    DailyCoupleQuestion("q39", DailyQuestionCategory.PLAYFUL, "Nếu tặng nhau một buổi hẹn dưới 200k nhưng thật vui, bạn sẽ rủ làm gì?", "How would you plan a super fun date under a tiny budget this week?"),

    DailyCoupleQuestion("q40", DailyQuestionCategory.FUTURE, "Trong 3 tháng tới, có một trải nghiệm chung nào bạn rất muốn thử?", "In the next 3 months, what shared experience do you want to try?"),
    DailyCoupleQuestion("q41", DailyQuestionCategory.FUTURE, "Cột mốc ngày yêu tiếp theo hai bạn muốn kỷ niệm theo cách giản dị hay đặc biệt?", "For your next milestone, do you prefer a cozy celebration or something special?"),
    DailyCoupleQuestion("q42", DailyQuestionCategory.FUTURE, "Một kỹ năng hoặc sở thích mới nào hai bạn có thể cùng học năm nay?", "What new hobby or skill could you learn side by side this year?"),
    DailyCoupleQuestion("q43", DailyQuestionCategory.FUTURE, "Thành phố hoặc vùng đất nào đứng đầu danh sách muốn cùng đặt chân tới?", "Which city or place tops your bucket list to visit together?"),
    DailyCoupleQuestion("q44", DailyQuestionCategory.FUTURE, "Một truyền thống riêng cho hai đứa vào mỗi ngày kỷ niệm nên là gì?", "What personal tradition would you love to start for your anniversaries?"),
    DailyCoupleQuestion("q45", DailyQuestionCategory.FUTURE, "Góc nhỏ nào trong ngôi nhà mơ ước hai bạn muốn cùng trang trí đầu tiên?", "Which corner of a future home would you decorate together first?"),
    DailyCoupleQuestion("q46", DailyQuestionCategory.FUTURE, "Tháng sau hai bạn muốn dành trọn một ngày cuối tuần cho điều gì?", "What do you want to dedicate one full weekend day to next month?"),
    DailyCoupleQuestion("q47", DailyQuestionCategory.FUTURE, "Nếu viết một mục tiêu chung cho 6 tháng tới, câu đó sẽ là gì?", "If you wrote one shared goal for the next 6 months, what would it be?"),
    DailyCoupleQuestion("q48", DailyQuestionCategory.FUTURE, "Một bữa tối tự nấu cùng nhau cuối tuần này sẽ có món gì?", "If you cooked dinner together this weekend, what would be on the menu?"),
    DailyCoupleQuestion("q49", DailyQuestionCategory.FUTURE, "Mùa nào sắp tới hai bạn háo hức cùng trải qua nhất và muốn làm gì?", "Which upcoming season are you most excited to spend together?"),
    DailyCoupleQuestion("q50", DailyQuestionCategory.FUTURE, "Năm năm nữa, bạn mong hai đứa vẫn giữ được thói quen nào hiện tại?", "Five years from now, which current habit do you hope you never lose?"),
    DailyCoupleQuestion("q51", DailyQuestionCategory.FUTURE, "Nếu tạo một hộp kỷ vật năm nay, bạn muốn bỏ món gì vào đầu tiên?", "If you started a memory box this year, what would go in it first?"),
    DailyCoupleQuestion("q52", DailyQuestionCategory.FUTURE, "Buổi sáng Chủ nhật trong mơ của hai bạn sẽ bắt đầu như thế nào?", "How would your dream Sunday morning together begin?"),

    DailyCoupleQuestion("q53", DailyQuestionCategory.DEEP_TALK, "Tuần này có lúc nào bạn cần một cái ôm hơn là lời khuyên không?", "Was there a moment this week when you needed a hug more than advice?"),
    DailyCoupleQuestion("q54", DailyQuestionCategory.DEEP_TALK, "Điều gì giúp bạn cảm nhận rõ nhất rằng mình đang được yêu thương?", "What helps you feel most genuinely loved and cared for?"),
    DailyCoupleQuestion("q55", DailyQuestionCategory.DEEP_TALK, "Khi hai bạn có hiểu lầm nhỏ, cách làm hòa nào hiệu quả nhất?", "When you have a small misunderstanding, what helps you reconnect fastest?"),
    DailyCoupleQuestion("q56", DailyQuestionCategory.DEEP_TALK, "Trong giai đoạn hiện tại, điều gì khiến bạn thấy nhẹ lòng khi chia sẻ cùng nhau?", "Lately, what feels most comforting to talk through together?"),
    DailyCoupleQuestion("q57", DailyQuestionCategory.DEEP_TALK, "Có điều gì bạn mong cả hai bớt lo lắng hơn trong tháng này?", "What do you wish both of you could worry a little less about this month?"),
    DailyCoupleQuestion("q58", DailyQuestionCategory.DEEP_TALK, "Khi bận rộn nhất, một tín hiệu nhỏ nào giúp hai bạn vẫn nhớ kết nối?", "During busy weeks, what small check-in keeps you feeling connected?"),
    DailyCoupleQuestion("q59", DailyQuestionCategory.DEEP_TALK, "Điều bạn mong nửa kia hiểu rõ hơn về cách bạn thể hiện tình cảm là gì?", "What do you wish your partner knew about how you show affection?"),
    DailyCoupleQuestion("q60", DailyQuestionCategory.DEEP_TALK, "Lúc nào bạn thấy cuộc trò chuyện giữa hai đứa cởi mở và thật nhất?", "When do your conversations feel the most honest and effortless?"),
    DailyCoupleQuestion("q61", DailyQuestionCategory.DEEP_TALK, "Một ranh giới lành mạnh nào giúp cả hai vừa có không gian riêng vừa gắn bó?", "What healthy rhythm gives you both personal space and closeness?"),
    DailyCoupleQuestion("q62", DailyQuestionCategory.DEEP_TALK, "Điều gì ở mối quan hệ này khiến bạn thấy bình an nhất khi nghĩ tới?", "What about your relationship gives you the deepest sense of calm?"),
    DailyCoupleQuestion("q63", DailyQuestionCategory.DEEP_TALK, "Nếu tuần tới chỉ ưu tiên làm tốt một điều cho nhau, bạn chọn điều gì?", "If next week you focused on doing just one kind thing for each other, what is it?"),
    DailyCoupleQuestion("q64", DailyQuestionCategory.DEEP_TALK, "Hôm nay tâm trạng của bạn từ 1 đến 10 là mấy, và vì sao?", "How is your energy from 1 to 10 today, and what is on your mind?"),
  )

  val LANDMARK_MILESTONES: List<Int> = listOf(
    100, 200, 300, 365, 500, 730, 1000, 1095, 1460, 1500, 1825, 2000, 2500, 3000, 3650,
  )

  /** Picks a deterministic prompt for [epochDay], safely wrapping negative or large values. */
  fun questionForEpochDay(epochDay: Long): DailyCoupleQuestion {
    val count = QUESTIONS.size
    val idx = (((epochDay % count) + count) % count).toInt()
    return QUESTIONS[idx]
  }

  /** Computes consecutive daily answer streak ending today or yesterday if today is not yet answered. */
  fun calculateAnswerStreak(answeredEpochDays: Set<Long>, todayEpochDay: Long): Int {
    if (answeredEpochDays.isEmpty()) return 0
    val anchor = when {
      todayEpochDay in answeredEpochDays -> todayEpochDay
      (todayEpochDay - 1L) in answeredEpochDays -> todayEpochDay - 1L
      else -> return 0
    }
    var streak = 0
    var cursor = anchor
    while (cursor in answeredEpochDays) {
      streak++
      cursor--
    }
    return streak
  }

  /** Returns the upcoming milestone strictly greater than [loveDays], surfacing landmark days cleanly. */
  fun nextLandmarkMilestone(loveDays: Int): Int {
    val safeDays = loveDays.coerceAtLeast(0)
    return LANDMARK_MILESTONES.firstOrNull { it > safeDays }
      ?: (((safeDays / 500) + 1) * 500)
  }

  /** Returns the milestone immediately preceding the next landmark so progress reflects the current leg. */
  fun previousLandmarkMilestone(loveDays: Int): Int {
    val safeDays = loveDays.coerceAtLeast(0)
    val next = nextLandmarkMilestone(safeDays)
    val index = LANDMARK_MILESTONES.indexOf(next)
    return when {
      index > 0 -> LANDMARK_MILESTONES[index - 1]
      index == 0 -> 0
      else -> ((next - 500).coerceAtLeast(LANDMARK_MILESTONES.last()))
    }
  }

  /** Computes normalized progress within the current milestone segment, clamped for visible progress bars. */
  fun milestoneProgressFraction(loveDays: Int): Float {
    val safeDays = loveDays.coerceAtLeast(0)
    val prev = previousLandmarkMilestone(safeDays)
    val next = nextLandmarkMilestone(safeDays)
    val span = (next - prev).coerceAtLeast(1)
    return ((safeDays - prev).toFloat() / span.toFloat()).coerceIn(0.05f, 1f)
  }

  /** Returns an optional special badge label when [milestoneDays] marks a year or millennium landmark. */
  fun landmarkBadgeText(milestoneDays: Int, isEnglish: Boolean): String? = when (milestoneDays) {
    365 -> if (isEnglish) "1 Year" else "1 năm bên nhau"
    730 -> if (isEnglish) "2 Years" else "2 năm bên nhau"
    1000 -> if (isEnglish) "1,000 Days" else "Cột mốc 1.000 ngày"
    1095 -> if (isEnglish) "3 Years" else "3 năm bên nhau"
    1460 -> if (isEnglish) "4 Years" else "4 năm bên nhau"
    1825 -> if (isEnglish) "5 Years" else "5 năm bên nhau"
    3650 -> if (isEnglish) "10 Years" else "10 năm bên nhau"
    else -> null
  }
}
