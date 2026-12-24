package view.modules.categories

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Light
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.light.ChartLineUp
import com.adamglin.phosphoricons.light.Invoice
import com.adamglin.phosphoricons.light.Shapes
import com.adamglin.phosphoricons.regular.Shapes
import com.felipegandra.generated.resources.*
import domain.entity.Category
import domain.entity.Subcategory
import domain.enums.CategoryType
import domain.structs.PageAddress
import org.jetbrains.compose.resources.stringResource
import utils.IconPaths
import view.modules.categories.components.CategoryListItem
import view.modules.categories.components.ListTypeItem
import view.shared.AddListItem
import view.shared.DefaultScreenHeader
import view.shared.DialogDelete
import view.shared.DialogReassignAndDelete
import viewModel.CategoryViewModel

@Composable
fun CategoriesScreen(
    viewModel: CategoryViewModel = remember { CategoryViewModel() },
) {

    var addCategoryButton by remember { mutableStateOf<Boolean>(false) }
    var addSubcategoryButton by remember { mutableStateOf<Boolean>(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(end = 15.dp, bottom = 15.dp)
            .border(1.dp, MaterialTheme.colors.onSurface, RoundedCornerShape(15.dp))
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colors.surface)
    ) {

        //===== HEADER
        DefaultScreenHeader(
            addresses = listOf(
                PageAddress(
                    iconVector = PhosphorIcons.Regular.Shapes,
                    iconSize = DpSize(21.dp, 18.dp),
                    name = stringResource(Res.string.nav_categories),
                    rootPath = true
                )
            )
        )

        //===== BODY
        val corner = 10.dp
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start,
                modifier = Modifier
                    .fillMaxHeight(0.85f)
                    .fillMaxWidth(0.85f)
                    .border(0.5.dp, MaterialTheme.colors.onSurface, shape = RoundedCornerShape(corner))
                    .clip(RoundedCornerShape(corner))
                    .background(MaterialTheme.colors.background.copy(0.6f))
                    .padding(30.dp)
            ) {
                Row {
                    //===== FIRST COLUMN
                    var activeType by remember { mutableStateOf<CategoryType?>(null) }
                    LaunchedEffect(activeType) {
                        activeType?.let { type ->
                            viewModel.selectType(type)
                            viewModel.getCategories(type)
                            addSubcategoryButton = false
                            addCategoryButton = true
                        }
                    }

                    Row(modifier = Modifier.weight(2f).fillMaxHeight()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            ListTypeItem(
                                icon = PhosphorIcons.Light.Invoice,
                                color = MaterialTheme.colors.primary,
                                isActive = activeType == CategoryType.EXPENSE,
                                label = stringResource(Res.string.category_type_expense)
                            ) {
                                activeType = CategoryType.EXPENSE
                            }

                            ListTypeItem(
                                icon = PhosphorIcons.Light.ChartLineUp,
                                color = MaterialTheme.colors.primary,
                                isActive = activeType == CategoryType.INCOME,
                                label = stringResource(Res.string.category_type_income)
                            ) {
                                activeType = CategoryType.INCOME
                            }
                        }
                    }
                    Divider(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colors.onSurface))


                    val categories by viewModel.categories.collectAsState()
                    val subCategories by viewModel.subcategories.collectAsState()
                    val selectedCategory by viewModel.selectedCategory.collectAsState()

                    //===== SECOND COLUMN
                    Row(modifier = Modifier.weight(3f).fillMaxHeight()) {

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(20.dp)
                        ) {
                            val listState = rememberLazyListState()
                            var activeCategory by remember { mutableStateOf(Category()) }

                            LaunchedEffect(selectedCategory) {
                                if (selectedCategory.id == 0L && activeCategory.id != 0L) {
                                    activeCategory = Category()
                                    addSubcategoryButton = false
                                }
                            }

                            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {

                                items(categories, key = { it.id }) { category ->

                                    val deleteDialogIsVisible = remember { mutableStateOf(false) }

                                    CategoryListItem(
                                        label = category.name,
                                        icon = if (category.icon.isBlank()) null else IconPaths.CATEGORY_PACK + category.icon,
                                        clickableIcon = true,
                                        hasSubItem = category.subcategories.size > 0,
                                        deleteDialogIsVisible = deleteDialogIsVisible,
                                        isActive = activeCategory == category,
                                        onUpdateConfirmation = {
                                            viewModel.updateCategory(
                                                category = category,
                                                name = it
                                            )
                                        },
                                        onSelectIcon = { viewModel.updateCategory(category = category, icon = it) },
                                        onContentClick = {
                                            activeCategory = category
                                            viewModel.getSubcategories(category)
                                            viewModel.selectCategory(category)
                                            addSubcategoryButton = true
                                        },
                                        deleteDialog = {
                                            val hasTransactions = remember(category.id) { viewModel.hasTransactions(category) }
                                            val dismiss = { deleteDialogIsVisible.value = false }

                                            when (hasTransactions) {
                                                true -> DialogReassignAndDelete(
                                                    title = stringResource(Res.string.delete_category_title),
                                                    icon = PhosphorIcons.Light.Shapes,
                                                    objectName = category.name,
                                                    message = stringResource(Res.string.delete_category_has_transactions),
                                                    emptyMessage = stringResource(Res.string.delete_category_no_other_categories),
                                                    options = categories.filter { it.id != category.id && it.type == category.type },
                                                    optionKey = { it.id },
                                                    optionName = { it.name },
                                                    onConfirm = { target ->
                                                        dismiss()
                                                        viewModel.reassignAndDelete(category, target)
                                                    },
                                                    onDismiss = dismiss
                                                )

                                                false -> DialogDelete(
                                                    title = stringResource(Res.string.delete_category_title),
                                                    icon = PhosphorIcons.Light.Shapes,
                                                    objectName = category.name,
                                                    alertText = stringResource(Res.string.delete_category_confirm, category.name),
                                                    onClickButton = {
                                                        dismiss()
                                                        viewModel.deleteCategory(category)
                                                    },
                                                    onDismiss = dismiss
                                                )

                                                // The check failed and was already reported.
                                                null -> LaunchedEffect(Unit) { dismiss() }
                                            }
                                        }
                                    )

                                }

                                item {
                                    if (addCategoryButton) {
                                        val value = remember { mutableStateOf("") }
                                        val isVisible = remember { mutableStateOf(false) }
                                        AddListItem(
                                            isVisible = isVisible,
                                            value = value,
                                            confirmationClick = {
                                                val name = value.value
                                                val type = viewModel.selectedType.value
                                                viewModel.addCategory(
                                                    Category(type = type, name = name, icon = "question-mark.svg")
                                                )
                                                viewModel.categories.value
                                                    .find { it.name == name && it.type == type }
                                                    ?.let { saved ->
                                                        activeCategory = saved
                                                        viewModel.selectCategory(saved)
                                                        viewModel.getSubcategories(saved)
                                                        addSubcategoryButton = true
                                                    }
                                            },
                                        )
                                    }

                                }

                            }
                            VerticalScrollbar(
                                adapter = rememberScrollbarAdapter(listState),
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                    Divider(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colors.onSurface))


                    //===== THIRD COLUMN
                    Row(modifier = Modifier.weight(3f).fillMaxHeight()) {

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(20.dp)
                        ) {
                            val listState = rememberLazyListState()


                            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {

                                items(subCategories, key = { it.id }) { subcategory ->

                                    val deleteDialogIsVisible = remember { mutableStateOf(false) }
                                    view.shared.ListItem(
                                        label = subcategory.name,
                                        hasSubItem = false,
                                        spaceBetween = 0.dp,
                                        deleteDialogIsVisible = deleteDialogIsVisible,
                                        onUpdateConfirmation = { viewModel.updateSubcategory(subcategory, it) },
                                        onContentClick = {},
                                        deleteDialog = {
                                            DialogDelete(
                                                title = stringResource(Res.string.delete_subcategory_title),
                                                icon = PhosphorIcons.Light.Shapes,
                                                objectName = subcategory.name,
                                                alertText = stringResource(Res.string.delete_subcategory_confirm, subcategory.name),
                                                onClickButton = { viewModel.deleteSubcategory(subcategory) },
                                                onDismiss = { deleteDialogIsVisible.value = false }
                                            )
                                        }
                                    )

                                }

                                item {
                                    if (addSubcategoryButton) {
                                        val value = remember { mutableStateOf("") }
                                        val isVisible = remember { mutableStateOf(false) }
                                        AddListItem(
                                            isVisible = isVisible,
                                            value = value,
                                            confirmationClick = {
                                                viewModel.addSubcategory(
                                                    Subcategory(
                                                        name = value.value,
                                                        category = viewModel.selectedCategory.value
                                                    )
                                                )
                                            }
                                        )
                                    }

                                }

                            }
                            VerticalScrollbar(
                                adapter = rememberScrollbarAdapter(listState),
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                    Divider(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colors.onSurface))
                }
            }
        }
    }
}