package com.example.domain

import com.example.data.model.GiftIdeaEntity

/** Xếp hạng gợi ý quà cục bộ theo sở thích chung + dịp; không cần mạng. Hoà điểm giữ nguyên thứ tự gốc. */
object GiftRanker {
  private fun normalize(interests: Set<String>) = interests.map { it.trim().lowercase() }.filter { it.isNotEmpty() }

  private fun targets(g: GiftIdeaEntity) = g.targetInterests.lowercase().split(',').map { it.trim() }

  private fun text(g: GiftIdeaEntity) = "${g.title} ${g.tag} ${g.category} ${g.description}".lowercase()

  /** Phải khớp ANNIVERSARY và FIRST_ANNIVERSARY trong GetPersonalizedGiftSuggestionsUseCase; gói nội dung (U-20) sẽ thay cầu nối này. */
  private const val ANNIVERSARY = "kỷ niệm ngày yêu"
  private const val FIRST_ANNIVERSARY = "kỷ niệm 1 năm"

  /** Dịp trùng tên hoặc quà dùng được cho "bất kỳ dịp nào". */
  private fun occasionFits(g: GiftIdeaEntity, occ: String): Boolean =
    occ.isNotEmpty() && g.suggestedOccasion.lowercase().let {
      it == occ || it.contains("bất kỳ") || it.contains("any") || (occ == FIRST_ANNIVERSARY && it == ANNIVERSARY)
    }

  /** Có ít nhất một khoá sở thích nằm trong nhãn đối tượng hoặc nội dung quà. */
  fun matchesAnyInterest(g: GiftIdeaEntity, interests: Set<String>): Boolean {
    val target = targets(g)
    val text = text(g)
    return normalize(interests).any { it in target || text.contains(it) }
  }

  /** Quà hợp [occasion] theo cùng luật mà [rank] dùng để cộng điểm. */
  fun fitsOccasion(g: GiftIdeaEntity, occasion: String): Boolean = occasionFits(g, occasion.trim().lowercase())

  /** Quét trực tiếp chuỗi targetInterests sau khi lowercase(), giữ nguyên ngữ nghĩa Unicode của split(',').trim(). */
  private fun hasTargetInterest(lowerTargets: String, key: String): Boolean {
    if (lowerTargets.isEmpty() || key.isEmpty()) return false
    var start = 0
    val len = lowerTargets.length
    while (start <= len) {
      val comma = lowerTargets.indexOf(',', start)
      val end = if (comma == -1) len else comma
      var s = start
      var e = end
      while (s < e && lowerTargets[s].isWhitespace()) s++
      while (e > s && lowerTargets[e - 1].isWhitespace()) e--
      if (e - s == key.length && lowerTargets.regionMatches(s, key, 0, key.length, ignoreCase = false)) {
        return true
      }
      if (comma == -1) break
      start = comma + 1
    }
    return false
  }

  private fun scoreIdea(g: GiftIdeaEntity, keys: List<String>, occ: String): Int {
    val lowerTargets = g.targetInterests.lowercase()
    val lowerText = text(g)
    var s = 0
    for (i in keys.indices) {
      val k = keys[i]
      if (hasTargetInterest(lowerTargets, k)) s += 3
      if (lowerText.contains(k)) s += 1
    }
    if (occasionFits(g, occ)) s += 2
    return s
  }

  fun rank(ideas: List<GiftIdeaEntity>, interests: Set<String>, occasion: String = ""): List<GiftIdeaEntity> {
    if (ideas.size <= 1) return ideas.toList()
    val keys = normalize(interests)
    val occ = occasion.trim().lowercase()
    if (keys.isEmpty() && occ.isEmpty()) return ideas.toList()

    val n = ideas.size
    val scores = IntArray(n) { idx -> scoreIdea(ideas[idx], keys, occ) }
    val indices = Array(n) { it }
    indices.sortWith { a, b ->
      val cmp = scores[b].compareTo(scores[a])
      if (cmp != 0) cmp else a.compareTo(b)
    }
    return List(n) { i -> ideas[indices[i]] }
  }
}
