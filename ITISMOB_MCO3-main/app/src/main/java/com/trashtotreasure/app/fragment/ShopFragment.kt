package com.trashtotreasure.app.fragment

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.trashtotreasure.app.CartActivity
import com.trashtotreasure.app.ProductDetailActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.adapter.FeaturedListingsAdapter
import com.trashtotreasure.app.adapter.ListingAdapter
import com.trashtotreasure.app.data.CatalogRepository
import com.trashtotreasure.app.data.Listing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ShopFragment : Fragment(R.layout.fragment_shop) {

    private data class Filters(
        val minimum: Long? = null,
        val maximum: Long? = null,
        val condition: String? = null,
        val location: String? = null
    ) {
        fun matches(item: Listing) =
            (minimum == null || item.price >= minimum) &&
                (maximum == null || item.price <= maximum) &&
                (condition == null || item.condition.equals(condition, ignoreCase = true)) &&
                (location == null || item.location.equals(location, ignoreCase = true))
    }

    private lateinit var adapter: ListingAdapter
    private lateinit var featured: FeaturedListingsAdapter
    private var filters = Filters()
    private var listings = emptyList<Listing>()
    private var status: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        filters = Filters(
            savedInstanceState?.getString("minimum")?.toLongOrNull(),
            savedInstanceState?.getString("maximum")?.toLongOrNull(),
            savedInstanceState?.getString("condition"),
            savedInstanceState?.getString("location")
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("minimum", filters.minimum?.toString())
        outState.putString("maximum", filters.maximum?.toString())
        outState.putString("condition", filters.condition)
        outState.putString("location", filters.location)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val open: (Listing) -> Unit = { item ->
            startActivity(ProductDetailActivity.intent(requireContext(), item.id))
        }
        adapter = ListingAdapter(onClick = open)
        featured = FeaturedListingsAdapter(open)
        view.findViewById<RecyclerView>(R.id.rvListings).apply {
            layoutManager = GridLayoutManager(context, 2).apply {
                spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int) = if (position < featured.itemCount) 2 else 1
                }
            }
            adapter = ConcatAdapter(featured, this@ShopFragment.adapter)
        }

        view.findViewById<ChipGroup>(R.id.chipsCategory)
            .setOnCheckedStateChangeListener { _, _ -> render() }
        view.findViewById<EditText>(R.id.etSearch).doAfterTextChanged { render() }
        view.findViewById<View>(R.id.btnFilters).setOnClickListener { showFilters() }
        view.findViewById<View>(R.id.btnCart).setOnClickListener {
            startActivity(Intent(requireContext(), CartActivity::class.java))
        }
        loadListings()
    }

    private fun loadListings() {
        val retry = requireView().findViewById<View>(R.id.btnRetryListings)
        retry.visibility = View.GONE
        status = "Loading marketplace…"
        render()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                listings = CatalogRepository.listings()
                status = if (listings.isEmpty()) "No listings are available yet." else null
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status = "Couldn't load the marketplace."
                retry.setOnClickListener { loadListings() }
                retry.visibility = View.VISIBLE
            }
            render()
        }
    }

    private fun render() {
        val root = view ?: return
        val chips = root.findViewById<ChipGroup>(R.id.chipsCategory)
        val category = chips.findViewById<Chip>(chips.checkedChipId)?.text?.toString() ?: "All"
        val search = root.findViewById<EditText>(R.id.etSearch).text.toString().trim()
        val matches = listings.filter { item ->
            (category == "All" || item.category.equals(category, ignoreCase = true)) &&
                (item.name.contains(search, ignoreCase = true) ||
                    item.description.contains(search, ignoreCase = true)) &&
                filters.matches(item)
        }
        featured.update(matches.filter { it.featured })
        adapter.update(matches)
        root.findViewById<RecyclerView>(R.id.rvListings).visibility =
            if (matches.isEmpty()) View.GONE else View.VISIBLE
        root.findViewById<TextView>(R.id.tvEmpty).apply {
            text = status ?: "No items match your filters."
            visibility = if (matches.isEmpty()) View.VISIBLE else View.GONE
        }
        root.findViewById<TextView>(R.id.btnFilters).text =
            if (filters == Filters()) "Filters" else "Filters •"
    }

    private fun showFilters() {
        val content = layoutInflater.inflate(R.layout.dialog_shop_filters, null)
        val minimum = content.findViewById<EditText>(R.id.etMinPrice)
        val maximum = content.findViewById<EditText>(R.id.etMaxPrice)
        minimum.setText(filters.minimum?.toString().orEmpty())
        maximum.setText(filters.maximum?.toString().orEmpty())

        val conditions = options(listings.map { it.condition }, filters.condition)
        val locations = options(listings.map { it.location }, filters.location)
        val condition = content.findViewById<Spinner>(R.id.spCondition)
        val location = content.findViewById<Spinner>(R.id.spLocation)
        setupSpinner(condition, "Any condition", conditions, filters.condition)
        setupSpinner(location, "Any location", locations, filters.location)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Marketplace filters")
            .setView(content)
            .setNeutralButton("Clear") { _, _ ->
                filters = Filters()
                render()
            }
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply", null)
            .show()
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val minText = minimum.text.toString().trim()
            val maxText = maximum.text.toString().trim()
            val min = minText.toLongOrNull()?.takeIf { it >= 0 }
            val max = maxText.toLongOrNull()?.takeIf { it >= 0 }
            when {
                minText.isNotEmpty() && min == null -> minimum.error = "Enter a valid price"
                maxText.isNotEmpty() && max == null -> maximum.error = "Enter a valid price"
                min != null && max != null && min > max -> maximum.error = "Enter at least the minimum price"
                else -> {
                    filters = Filters(min, max, conditions.getOrNull(condition.selectedItemPosition - 1),
                        locations.getOrNull(location.selectedItemPosition - 1))
                    render()
                    dialog.dismiss()
                }
            }
        }
    }

    private fun options(values: List<String>, selected: String?) =
        (values + listOfNotNull(selected)).filter { it.isNotBlank() }.distinct().sorted()

    private fun setupSpinner(spinner: Spinner, hint: String, choices: List<String>, selected: String?) {
        spinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, listOf(hint) + choices)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinner.setSelection(selected?.let { choices.indexOf(it) + 1 } ?: 0)
    }
}
