package org.rhythmeta.maimaid.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

class ConstantTableRepository(
    private val catalogRepository: CatalogRepository,
    private val scoreRepository: ScoreRepository,
    private val profileRepository: ProfileRepository,
) {
    fun observeConstantTable(): Flow<ConstantTableResponse> = combine(
        catalogRepository.songs,
        catalogRepository.sheets,
        scoreRepository.observeActiveScores(),
        profileRepository.activeProfile,
        catalogRepository.versions,
    ) { songs, sheets, scores, profile, versions ->
        val server = profile?.server ?: "jp"
        ConstantTableCalculator.build(
            songs = songs,
            sheets = sheets,
            scores = scores.filter { it.profileId == profile?.id },
            userName = profile?.name,
            server = server,
            version = RatingUtils.latestVersionForServer(songs, sheets, versions, server),
        )
    }.flowOn(Dispatchers.Default)
}
