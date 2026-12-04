package com.dokkl.gagyebu.data.local

import androidx.room.TypeConverter
import java.time.LocalDate

class Converters {
    /** LocalDate 는 epochDay(Long)로 저장한다. 타임존 영향을 받지 않는다. */
    @TypeConverter
    fun fromLocalDate(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun toLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)
}
