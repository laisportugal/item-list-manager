import { ComponentFixture, TestBed, fakeAsync, tick, flush } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ItemListComponent } from './item-list.component';
import { ItemService } from '../item.service';
import { ItemPage } from '../item.model';

function buildPage(descriptions: string[]): ItemPage {
  return {
    items: descriptions.map((description, i) => ({ id: i + 1, description })),
    page: 0,
    size: 20,
    totalItems: descriptions.length,
    totalPages: 1,
  };
}

function getInput(nativeElement: HTMLElement, testid: string): HTMLInputElement {
  return nativeElement.querySelector(`[data-testid="${testid}"] input`) as HTMLInputElement;
}

describe('ItemListComponent', () => {
  let fixture: ComponentFixture<ItemListComponent>;
  let serviceSpy: jasmine.SpyObj<ItemService>;
  let snackBarSpy: jasmine.SpyObj<MatSnackBar>;

  beforeEach(async () => {
    serviceSpy = jasmine.createSpyObj('ItemService', ['getItems', 'createItem', 'deleteItem']);
    serviceSpy.getItems.and.returnValue(of(buildPage(['First item', 'Second item'])));
    serviceSpy.createItem.and.returnValue(of({ id: 3, description: 'Third item' }));
    serviceSpy.deleteItem.and.returnValue(of(undefined));

    await TestBed.configureTestingModule({
      imports: [ItemListComponent, NoopAnimationsModule],
      providers: [{ provide: ItemService, useValue: serviceSpy }],
    }).compileComponents();

    fixture = TestBed.createComponent(ItemListComponent);
    snackBarSpy = spyOn(fixture.debugElement.injector.get(MatSnackBar), 'open') as unknown as jasmine.SpyObj<MatSnackBar>;
    fixture.detectChanges();
  });

  it('renders items returned by service', () => {
    const rows = fixture.nativeElement.querySelectorAll('mat-row');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('First item');
    expect(rows[1].textContent).toContain('Second item');
  });

  it('search input change triggers getItems with query', fakeAsync(() => {
    serviceSpy.getItems.and.returnValue(of(buildPage(['First item'])));

    const input = getInput(fixture.nativeElement, 'search-input');
    input.value = 'first';
    input.dispatchEvent(new Event('input'));
    tick(300);
    fixture.detectChanges();

    expect(serviceSpy.getItems).toHaveBeenCalledWith(0, 20, 'first');
    flush();
  }));

  it('add form submit calls createItem then refreshes list', fakeAsync(() => {
    const addInput = getInput(fixture.nativeElement, 'add-input');
    addInput.value = 'Third item';
    addInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const addButton: HTMLButtonElement = fixture.nativeElement.querySelector('[data-testid="add-button"]');
    addButton.click();
    tick();
    fixture.detectChanges();

    expect(serviceSpy.createItem).toHaveBeenCalledWith('Third item');
    expect(serviceSpy.getItems).toHaveBeenCalledTimes(2);
    flush();
  }));

  it('delete button calls deleteItem then refreshes list', fakeAsync(() => {
    const deleteButton: HTMLButtonElement = fixture.nativeElement.querySelector('[data-testid="delete-1"]');
    deleteButton.click();
    tick();
    fixture.detectChanges();

    expect(serviceSpy.deleteItem).toHaveBeenCalledWith(1);
    expect(serviceSpy.getItems).toHaveBeenCalledTimes(2);
  }));

  it('shows snackbar when load fails', () => {
    serviceSpy.getItems.and.returnValue(throwError(() => new Error('Network error')));
    fixture.componentInstance.load();
    expect(snackBarSpy).toHaveBeenCalledWith('Failed to load items', 'Dismiss', jasmine.any(Object));
  });

  it('shows snackbar and resets loading when add fails', fakeAsync(() => {
    serviceSpy.createItem.and.returnValue(throwError(() => new Error('Network error')));

    const addInput = getInput(fixture.nativeElement, 'add-input');
    addInput.value = 'New item';
    addInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    fixture.nativeElement.querySelector('[data-testid="add-button"]').click();
    tick();
    fixture.detectChanges();

    expect(snackBarSpy).toHaveBeenCalledWith('Failed to add item', 'Dismiss', jasmine.any(Object));
    expect(fixture.componentInstance.loading).toBeFalse();
    flush();
  }));

  it('shows snackbar when delete fails', fakeAsync(() => {
    serviceSpy.deleteItem.and.returnValue(throwError(() => new Error('Network error')));

    fixture.nativeElement.querySelector('[data-testid="delete-1"]').click();
    tick();
    fixture.detectChanges();

    expect(snackBarSpy).toHaveBeenCalledWith('Failed to delete item', 'Dismiss', jasmine.any(Object));
  }));

  it('onPage updates page and size then reloads', fakeAsync(() => {
    fixture.componentInstance.onPage({ pageIndex: 2, pageSize: 10, length: 100 });
    tick();
    fixture.detectChanges();

    expect(fixture.componentInstance.page).toBe(2);
    expect(fixture.componentInstance.size).toBe(10);
    expect(serviceSpy.getItems).toHaveBeenCalledWith(2, 10, '');
  }));
});
