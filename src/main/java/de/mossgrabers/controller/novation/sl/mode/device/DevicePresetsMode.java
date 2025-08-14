// Written by Jürgen Moßgraber - mossgrabers.de
// (c) 2017-2025
// Licensed under LGPLv3 - http://www.gnu.org/licenses/lgpl-3.0.txt

package de.mossgrabers.controller.novation.sl.mode.device;

import de.mossgrabers.controller.novation.sl.SLConfiguration;
import de.mossgrabers.controller.novation.sl.controller.SLControlSurface;
import de.mossgrabers.controller.novation.sl.controller.SLDisplay;
import de.mossgrabers.framework.controller.display.ITextDisplay;
import de.mossgrabers.framework.daw.IBrowser;
import de.mossgrabers.framework.daw.IModel;
import de.mossgrabers.framework.daw.data.IBrowserColumn;
import de.mossgrabers.framework.daw.data.IBrowserColumnItem;
import de.mossgrabers.framework.daw.data.IItem;
import de.mossgrabers.framework.featuregroup.AbstractParameterMode;
import de.mossgrabers.framework.mode.Modes;
import de.mossgrabers.framework.utils.ButtonEvent;
import de.mossgrabers.framework.utils.StringUtils;


/**
 * Browser mode.
 *
 * @author Jürgen Moßgraber
 */
public class DevicePresetsMode extends AbstractParameterMode<SLControlSurface, SLConfiguration, IItem>
{

    /** Selection modes. */
    public static final int SELECTION_OVERVIEW = 0;
    public static final int SELECTION_RESULT = 1;
    public static final int SELECTION_FILTER = 2;
    public static final int SELECTION_CONTENT_TYPE = 3;

    private int selectionMode;
    private int filterColumn;
    private int contentTypeIndex;


    /**
     * Constructor.
     *
     * @param surface The surface
     * @param model The model
     */

    public DevicePresetsMode (final SLControlSurface surface, final IModel model)
    {
        super ("Browser", surface, model);
        this.selectionMode = SELECTION_OVERVIEW;
        this.filterColumn = 0;
        this.contentTypeIndex = 0;

        // Set browser to VST plugins first if available
        final IBrowser browser = model.getBrowser();
        if (browser != null && browser.isActive()) {
            String[] types = browser.getContentTypeNames();
            for (int i = 0; i < types.length; i++) {
                if (types[i].toLowerCase().contains("vst") || types[i].toLowerCase().contains("plugin")) {
                    while (browser.getSelectedContentTypeIndex() != i) {
                        if (browser.getSelectedContentTypeIndex() < i)
                            browser.nextContentType();
                        else
                            browser.previousContentType();
                    }
                    this.contentTypeIndex = i;
                    break;
                }
            }
        }
    }

    // /** {@inheritDoc} */
    // @Override
    // public void onKnobValue (final int index, final int value)
    // {
    //     final boolean isInc = this.model.getValueChanger ().isIncrease (value);

    //     final IBrowser browser = this.model.getBrowser ();
    //     if (browser == null)
    //         return;

    //     switch (index)
    //     {
    //         case 0:
    //         case 1:
    //             if (isInc)
    //                 browser.nextContentType ();
    //             else
    //                 browser.previousContentType ();
    //             break;
    //         case 2:
    //         case 3:
    //             if (isInc)
    //                 browser.selectNextFilterColumn ();
    //             else
    //                 browser.selectPreviousFilterColumn ();
    //             break;
    //         case 4:
    //         case 5:
    //             if (isInc)
    //                 browser.getSelectedFilterColumn ().selectNextItem ();
    //             else
    //                 browser.getSelectedFilterColumn ().selectPreviousItem ();
    //             break;
    //         case 6:
    //         case 7:
    //             if (isInc)
    //                 browser.selectNextResult ();
    //             else
    //                 browser.selectPreviousResult ();
    //             break;
    //         default:
    //             // Not used
    //             break;
    //     }
    // }


    /** {@inheritDoc} */
    @Override
    public void onButton (final int row, final int index, final ButtonEvent event)
    {
        final IBrowser browser = this.model.getBrowser ();
        if (browser == null || !browser.isActive ())
            return;

        switch (this.selectionMode)
        {
            case SELECTION_OVERVIEW:
                // 0/1: switch content type, 2-7: select filter columns
                if (index == 0 && browser.hasPreviousContentType ()) {
                    browser.previousContentType ();
                    this.contentTypeIndex = browser.getSelectedContentTypeIndex ();
                } else if (index == 1 && browser.hasNextContentType ()) {
                    browser.nextContentType ();
                    this.contentTypeIndex = browser.getSelectedContentTypeIndex ();
                } else if (index >= 2 && index < 2 + browser.getFilterColumnCount ()) {
                    this.filterColumn = index - 2;
                    this.selectionMode = SELECTION_FILTER;
                } else if (index == 7) {
                    this.selectionMode = SELECTION_RESULT;
                }
                break;

            case SELECTION_CONTENT_TYPE:
                // Not used, fallback to overview
                this.selectionMode = SELECTION_OVERVIEW;
                break;

            case SELECTION_FILTER:
                // 0/1: navigate filter items, 6: back to overview
                if (index == 0) {
                    browser.selectPreviousFilterItem (this.filterColumn);
                } else if (index == 1) {
                    browser.selectNextFilterItem (this.filterColumn);
                } else if (index == 6) {
                    this.selectionMode = SELECTION_OVERVIEW;
                } else if (index == 7) {
                    this.selectionMode = SELECTION_RESULT;
                }
                break;

            case SELECTION_RESULT:
                // 0/1: navigate results, 6: back to overview, 7: commit
                if (index == 0) {
                    browser.selectPreviousResult ();
                } else if (index == 1) {
                    browser.selectNextResult ();
                } else if (index == 6) {
                    this.selectionMode = SELECTION_OVERVIEW;
                } else if (index == 7) {
                    browser.stopBrowsing (true);
                    this.surface.getModeManager ().setActive (Modes.TRACK_DETAILS);
                    this.selectionMode = SELECTION_OVERVIEW;
                }
                break;

            default:
                break;
        }
    }



    /** {@inheritDoc} */
    @Override
    public void updateDisplay ()
    {
        final ITextDisplay d = this.surface.getTextDisplay ().clear ();
        final IBrowser browser = this.model.getBrowser ();
        if (!browser.isActive ()) {
            d.setRow (0, "                     No active Browsing Session.                       ");
            d.setRow (1, "                        Press Browse again...                          ");
            d.done (0).done (1);
            return;
        }

        switch (this.selectionMode)
        {
            case SELECTION_OVERVIEW:
                // Show content type overview and filter columns
                String contentType = browser.getSelectedContentType ();
                d.setBlock (0, 0, "Type:").setBlock (1, 0, contentType);
                String[] filterNames = browser.getFilterColumnNames ();
                for (int i = 0; i < browser.getFilterColumnCount (); i++) {
                    final IBrowserColumn column = browser.getFilterColumn (i);
                    final String columnName = column.doesExist () ? StringUtils.shortenAndFixASCII (filterNames[i] + ":", 8) : "";
                    d.setCell (0, 2 + i, columnName).setCell (1, 2 + i, column.doesCursorExist () ? column.getCursorName () : "");
                }
                break;

            case SELECTION_FILTER:
                final IBrowserColumnItem[] items = browser.getFilterColumn (this.filterColumn).getItems ();
                for (int i = 0; i < browser.getNumFilterColumnEntries (); i++) {
                    final String name = StringUtils.fixASCII (items[i].getName ());
                    String text = (items[i].isSelected () ? SLDisplay.RIGHT_ARROW : " ") + name + "                ";
                    if (!name.isEmpty ()) {
                        final String hitStr = "(" + items[i].getHitCount () + ")";
                        text = text.substring (0, 17 - hitStr.length ()) + hitStr;
                    }
                    d.setCell (i % 2, i / 2, text);
                }
                break;

            case SELECTION_RESULT:
                final IBrowserColumnItem[] results = browser.getResultColumnItems ();
                for (int i = 0; i < browser.getNumResults (); i++) {
                    d.setCell (i % 2, i / 2, (results[i].isSelected () ? SLDisplay.RIGHT_ARROW : " ") + results[i].getName ());
                }
                break;

            default:
                break;
        }
        d.done (0).done (1);
    }

    /**
     * Get the current selection mode.
     *
     * @return The current selection mode
     */
    public int getSelectionMode ()
    {
        return this.selectionMode;
    }


    // Navigation is now handled in onButton for all browser features.
}