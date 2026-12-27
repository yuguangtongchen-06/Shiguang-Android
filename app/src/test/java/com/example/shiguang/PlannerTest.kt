package com.example.shiguang

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PlannerTest {
    private val start=LocalDate.of(2026,1,31)
    private val course=Entry(Kind.CLASS,start,"Math",time="08:00",end="09:40",weeks=5,interval=2)
    @Test fun alternateWeekBoundaries() {
        assertFalse(course.occurs(start.minusWeeks(2)))
        assertTrue(course.occurs(start))
        assertFalse(course.occurs(start.plusWeeks(1)))
        assertTrue(course.occurs(start.plusWeeks(4)))
        assertFalse(course.occurs(start.plusWeeks(6)))
    }
    @Test fun overlapIsSymmetricAndTouchingIsAllowed() {
        val exam=Entry(Kind.EXAM,start.plusWeeks(2),"Exam",time="09:00",end="10:00")
        assertTrue(course.conflict(exam))
        assertTrue(exam.conflict(course))
        assertFalse(exam.copy(time="09:40").conflict(course))
        assertFalse(course.conflict(exam.copy(day=start.plusWeeks(1))))
    }
    @Test fun repeatAndUndo() {
        val task=Entry(Kind.TODO,start,"Read",repeat=3)
        val next=listOf(task).toggle(task)
        assertEquals(LocalDate.of(2026,2,28),next.last().day)
        assertEquals(listOf(task),next.toggle(next.first()))
        assertEquals("50%",next.rate())
    }
    @Test fun creditsAreExactAndSeparate() {
        val a=Entry(Kind.CREDIT,start,"A",credits=0.1,done=true)
        val list=listOf(a,a.copy(credits=0.2),a.copy(credits=1.5,done=false))
        assertEquals("0.3",list.total(true))
        assertEquals("1.5",list.total(false))
        assertFalse(a.occurs(start))
        assertNotNull(a.copy(credits=0.0).validation())
    }
    @Test fun invalidCourse() {
        assertNotNull(course.copy(end="07:00").validation())
        assertNotNull(course.copy(weeks=0).validation())
        assertNull(course.validation())
    }
}
