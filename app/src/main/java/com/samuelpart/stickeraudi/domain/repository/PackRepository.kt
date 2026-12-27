package com.samuelpart.stickeraudi.domain.repository

import com.samuelpart.stickeraudi.domain.model.*
import kotlinx.coroutines.flow.Flow

interface PackRepository {
    fun observe(): Flow<List<Pack>>
    suspend fun save(input: PackInput, previous: Pack? = null): Result<Pack>
    suspend fun delete(pack: Pack): Result<Unit>
}
