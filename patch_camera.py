import pathlib
p = pathlib.Path(r'C:\Folder_D\Project\Device Info\app\src\main\java\com\dan\deviceinfo\ui\screen\tests\CameraTestScreen.kt')
t = p.read_text(encoding='utf-8')

# Replace first ButtonGroup (camera selection)
old1 = """                    // ButtonGroup untuk memilih tiap kamera secara individu
                    ButtonGroup(
                        overflowIndicator = { menuState ->
                            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        cameras.forEach { cam ->
                            val isSelected = cam.id == activeCam.id
                            val isTested = cam.id in testedCameraIds
                            toggleableItem(
                                checked = isSelected,
                                label = cam.shortLabel,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        selectedCamera = cam
                                    }
                                },
                                icon = if (isTested) {
                                    {
                                        MaterialSymbol.Outlined.Rounded(
                                            icon = "check",
                                            size = 16.dp
                                        )
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }"""

new1 = """                    // Pilihan kamera individu: langsung tampil & scrollable tanpa tombol menu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                    ) {
                        cameras.forEachIndexed { index, cam ->
                            val isSelected = cam.id == activeCam.id
                            val isTested = cam.id in testedCameraIds
                            ToggleButton(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        selectedCamera = cam
                                    }
                                },
                                shapes = connectedToggleShapes(index = index, count = cameras.size),
                                colors = ToggleButtonDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier.semantics { role = Role.RadioButton }
                            ) {
                                if (isTested) {
                                    MaterialSymbol.Outlined.Rounded(
                                        icon = "check",
                                        size = 16.dp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = cam.shortLabel,
                                    maxLines = 1
                                )
                            }
                        }
                    }"""

t = t.replace(old1, new1)

# Replace second ButtonGroup (aspect ratio)
old2 = """                    // ButtonGroup untuk memilih aspect ratio yang didukung sistem
                    if (activeCam.aspectOptions.isNotEmpty()) {
                        ButtonGroup(
                            overflowIndicator = { menuState ->
                                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            activeCam.aspectOptions.forEach { option ->
                                toggleableItem(
                                    checked = option.label == activeRatio?.label,
                                    label = option.label,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            selectedAspect = option
                                        }
                                    }
                                )
                            }
                        }
                    }"""

new2 = """                    // Pilihan aspect ratio: langsung tampil & scrollable tanpa tombol menu
                    if (activeCam.aspectOptions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                        ) {
                            activeCam.aspectOptions.forEachIndexed { index, option ->
                                ToggleButton(
                                    checked = option.label == activeRatio?.label,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            selectedAspect = option
                                        }
                                    },
                                    shapes = connectedToggleShapes(
                                        index = index,
                                        count = activeCam.aspectOptions.size
                                    ),
                                    colors = ToggleButtonDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ),
                                    modifier = Modifier.semantics { role = Role.RadioButton }
                                ) {
                                    Text(
                                        text = option.label,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }"""

t = t.replace(old2, new2)

p.write_text(t, encoding='utf-8')
print('ButtonGroups replaced')