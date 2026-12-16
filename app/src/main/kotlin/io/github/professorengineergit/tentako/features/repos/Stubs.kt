package io.github.professorengineergit.tentako.features.repos

import androidx.compose.runtime.Composable
import io.github.professorengineergit.tentako.ui.ComingSoon
import io.github.professorengineergit.tentako.ui.MainViewModel

@Composable fun ResolveScreen(page: RepoPage.Code, main: MainViewModel) = ComingSoon(main)
@Composable fun CodeScreen(repo: String, ref: String, path: String, lines: LineRange?, main: MainViewModel) = ComingSoon(main)
@Composable fun CommitsScreen(repo: String, ref: String, path: String, main: MainViewModel) = ComingSoon(main)
@Composable fun PullsScreen(repo: String, main: MainViewModel) = ComingSoon(main)
@Composable fun ReleasesScreen(repo: String, main: MainViewModel) = ComingSoon(main)
@Composable fun ReleaseScreen(repo: String, tag: String?, main: MainViewModel) = ComingSoon(main)
@Composable fun BranchesScreen(repo: String, tags: Boolean, main: MainViewModel) = ComingSoon(main)
@Composable fun PeopleScreen(repo: String, section: RepoSection, main: MainViewModel) = ComingSoon(main)
@Composable fun ReposSettingsScreen(main: MainViewModel) = ComingSoon(main)
