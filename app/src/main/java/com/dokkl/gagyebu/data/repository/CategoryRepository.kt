package com.dokkl.gagyebu.data.repository

import androidx.room.withTransaction
import com.dokkl.gagyebu.data.local.AppDatabase
import com.dokkl.gagyebu.data.local.CategoryDao
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.MerchantRuleDao
import com.dokkl.gagyebu.data.local.TransactionDao
import com.dokkl.gagyebu.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

data class CategoryWithCount(val category: CategoryEntity, val usageCount: Int)

/** 카테고리 관리 (추가·편집·순서·삭제) */
@Singleton
class CategoryRepository @Inject constructor(
    private val db: AppDatabase,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val merchantRuleDao: MerchantRuleDao,
) {
    fun observeWithCounts(type: TransactionType): Flow<List<CategoryWithCount>> =
        combine(categoryDao.observeByType(type), categoryDao.observeUsageCounts()) { categories, usages ->
            val counts = usages.associate { it.categoryId to it.count }
            categories.map { CategoryWithCount(it, counts[it.id] ?: 0) }
        }

    /** 목록 맨 뒤에 추가한다 */
    suspend fun add(name: String, type: TransactionType, color: Long, emoji: String): Long {
        val nextOrder = (categoryDao.maxSortOrder(type) ?: -1) + 1
        return categoryDao.insert(CategoryEntity(name = name.trim(), type = type, color = color, sortOrder = nextOrder, emoji = emoji))
    }

    suspend fun update(category: CategoryEntity) = categoryDao.update(category.copy(name = category.name.trim()))

    /** 화면에 보이는 순서대로 sortOrder 를 0, 1, 2... 로 다시 매긴다 (기존 값이 겹쳐 있어도 정리된다) */
    suspend fun reorder(orderedIds: List<Long>) = db.withTransaction {
        orderedIds.forEachIndexed { index, id -> categoryDao.updateSortOrder(id, index) }
    }

    suspend fun usageCount(id: Long): Int = categoryDao.usageCount(id)

    /**
     * 카테고리를 삭제한다. 내역이 있으면 [moveTo] 로 옮긴 뒤 삭제한다 (내역 FK 가 RESTRICT 라 그냥은 못 지운다).
     * 학습된 가맹점 규칙도 함께 옮겨서, 다음 자동 인식도 옮긴 카테고리로 들어가게 한다.
     */
    suspend fun delete(category: CategoryEntity, moveTo: Long?) = db.withTransaction {
        if (moveTo != null) {
            transactionDao.reassignCategory(category.id, moveTo)
            merchantRuleDao.reassignCategory(category.id, moveTo)
        }
        categoryDao.delete(category)
    }
}
