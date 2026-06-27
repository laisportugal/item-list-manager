import { Component, OnInit } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { debounceTime, distinctUntilChanged } from 'rxjs/operators';
import { MatTableModule } from '@angular/material/table';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { ItemService } from '../item.service';
import { Item } from '../item.model';

const SNACK_DURATION = 3000;

@Component({
  selector: 'app-item-list',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    MatTableModule,
    MatPaginatorModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatSnackBarModule,
  ],
  templateUrl: './item-list.component.html',
  styleUrl: './item-list.component.scss',
})
export class ItemListComponent implements OnInit {
  items: Item[] = [];
  totalItems = 0;
  page = 0;
  size = 20;

  searchControl = new FormControl('');
  addControl = new FormControl('');
  loading = false;
  displayedColumns = ['description', 'actions'];

  constructor(private itemService: ItemService, private snackBar: MatSnackBar) {}

  ngOnInit(): void {
    this.load();
    this.searchControl.valueChanges
      .pipe(debounceTime(300), distinctUntilChanged())
      .subscribe(query => {
        this.page = 0;
        this.load(query ?? '');
      });
  }

  load(query: string = this.searchControl.value ?? ''): void {
    this.itemService.getItems(this.page, this.size, query).subscribe({
      next: result => {
        this.items = result.items;
        this.totalItems = result.totalItems;
      },
      error: () => this.snackBar.open('Failed to load items', 'Dismiss', { duration: SNACK_DURATION }),
    });
  }

  add(): void {
    const description = this.addControl.value?.trim() ?? '';
    if (!description) return;
    this.loading = true;
    this.itemService.createItem(description).subscribe({
      next: () => {
        this.addControl.reset();
        this.load();
      },
      error: () => {
        this.snackBar.open('Failed to add item', 'Dismiss', { duration: SNACK_DURATION });
        this.loading = false;
      },
      complete: () => (this.loading = false),
    });
  }

  delete(id: number): void {
    this.itemService.deleteItem(id).subscribe({
      next: () => this.load(),
      error: () => this.snackBar.open('Failed to delete item', 'Dismiss', { duration: SNACK_DURATION }),
    });
  }

  onPage(event: PageEvent): void {
    this.page = event.pageIndex;
    this.size = event.pageSize;
    this.load();
  }
}
