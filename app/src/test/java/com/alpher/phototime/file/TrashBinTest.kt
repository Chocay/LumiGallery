package com.alpher.phototime.file

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 回收站的文件名规则。
 *
 * 这套规则替代了系统的 trash 机制，所以每一条都得钉住：
 *  - 进回收站加一个点，出去去掉一个点，来回一次名字必须原样；
 *  - 撞名（同一张删两次）要加序号，且序号在扩展名**前面**，
 *    否则 `IMG_1.jpg(1)` 这种文件名在相册里认不出是 jpg；
 *  - 恢复时如果原位置已经有同名文件，也不能覆盖用户现在的文件。
 */
class TrashBinTest {

    @Test
    fun 进回收站只在名字前加一个点() {
        assertEquals(".IMG_0001.jpg", TrashBin.trashNameOf("IMG_0001.jpg"))
        assertEquals(".clip.mp4", TrashBin.trashNameOf("clip.mp4"))
    }

    @Test
    fun 出回收站去掉那个点() {
        assertEquals("IMG_0001.jpg", TrashBin.originalNameOf(".IMG_0001.jpg"))
        assertEquals("read.txt", TrashBin.originalNameOf(".read.txt"))
    }

    @Test
    fun 不撞名时用原名加点() {
        assertEquals(
            ".IMG_0001.jpg",
            TrashBin.uniqueTrashName(emptySet(), "IMG_0001.jpg")
        )
    }

    @Test
    fun 撞名时序号在扩展名前面() {
        assertEquals(
            ".IMG_0001(1).jpg",
            TrashBin.uniqueTrashName(setOf(".IMG_0001.jpg"), "IMG_0001.jpg")
        )
        assertEquals(
            ".IMG_0001(2).jpg",
            TrashBin.uniqueTrashName(
                setOf(".IMG_0001.jpg", ".IMG_0001(1).jpg"),
                "IMG_0001.jpg"
            )
        )
    }

    @Test
    fun 无扩展名的文件撞名也能加序号() {
        assertEquals(
            ".README(1)",
            TrashBin.uniqueTrashName(setOf(".README"), "README")
        )
    }

    @Test
    fun 恢复时不覆盖原位置已有文件() {
        assertEquals(
            "IMG_0001.jpg",
            TrashBin.uniqueTargetName(emptySet(), "IMG_0001.jpg")
        )
        assertEquals(
            "IMG_0001(1).jpg",
            TrashBin.uniqueTargetName(setOf("IMG_0001.jpg"), "IMG_0001.jpg")
        )
    }
}
